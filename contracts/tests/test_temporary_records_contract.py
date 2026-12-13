"""Validate D1 payloads against the actual contract; no backend is required."""

import copy
from pathlib import Path
import unittest

from jsonschema import Draft202012Validator, FormatChecker
from openapi_spec_validator import validate
import yaml


CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"


class UniqueKeyLoader(yaml.SafeLoader):
    """Do not silently discard duplicate mapping keys after a contract merge."""


def unique_mapping(loader, node, deep=False):
    result = {}
    for key_node, value_node in node.value:
        key = loader.construct_object(key_node, deep=deep)
        if key in result:
            raise ValueError(f"Duplicate YAML key: {key}")
        result[key] = loader.construct_object(value_node, deep=deep)
    return result


UniqueKeyLoader.add_constructor(
    yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, unique_mapping
)


class TemporaryRecordsContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = yaml.load(CONTRACT.read_text(), Loader=UniqueKeyLoader)

    def errors(self, schema, payload):
        validator = Draft202012Validator(
            {
                "$ref": f"#/components/schemas/{schema}",
                "components": self.spec["components"],
            },
            format_checker=FormatChecker(),
        )
        return list(validator.iter_errors(payload))

    def registration(self, kind):
        result = {
            "personId": "019ac400-0000-7000-8000-000000000001",
            "householdId": "019ac400-0000-7000-8000-000000000002",
            "startDate": "2026-11-10",
            "expectedEndDate": "2026-11-20",
            "reason": "Thăm gia đình",
        }
        if kind == "Absence":
            result["destination"] = "Đà Nẵng"
        else:
            result["apartmentId"] = "019ac400-0000-7000-8000-000000000003"
            result["previousLocation"] = "Hà Nội"
        return result

    def record(self, kind, status="REGISTERED"):
        result = self.registration(kind)
        result.update(
            id="019ac400-0000-7000-8000-000000000004",
            status=status,
            createdAt="2026-11-09T07:00:00Z",
            updatedAt="2026-11-09T07:00:00Z",
        )
        if status == "ENDED":
            result["actualEndDate"] = "2026-11-15"
        if status == "CANCELLED":
            result["cancelledAt"] = "2026-11-09T08:00:00Z"
        return result

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_documented_examples_match_schemas(self):
        for name, schema in self.spec["components"]["schemas"].items():
            if name.startswith("Temporary"):
                for example in schema.get("examples", []):
                    with self.subTest(schema=name, example=example):
                        self.assertFalse(self.errors(name, example))

    def test_duplicate_keys_are_rejected(self):
        with self.assertRaisesRegex(ValueError, "Duplicate YAML key"):
            yaml.load("paths: {}\npaths: {}\n", Loader=UniqueKeyLoader)

    def test_operations_security_errors_and_shared_filters(self):
        for plural, kind in [("absences", "Absence"), ("residences", "Residence")]:
            path = f"/api/v1/temporary-{plural}"
            collection = self.spec["paths"][path]
            expected_filters = {"page", "size", "sort", "personId", "householdId", "status", "dateFrom", "dateTo"}
            actual_filters = {
                self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
                for p in collection["get"]["parameters"]
            }
            self.assertEqual(expected_filters, actual_filters)
            operations = [collection["get"], collection["post"]]
            for action in ["end", "cancel"]:
                operation = self.spec["paths"][path + "/{id}/" + action]["post"]
                self.assertEqual(f"{action}Temporary{kind}", operation["operationId"])
                self.assertIn("409", operation["responses"])
                self.assertIn("404", operation["responses"])
                operations.append(operation)
            self.assertNotIn("requestBody", operations[-1])
            for operation in operations:
                with self.subTest(operation=operation["operationId"]):
                    self.assertEqual([{"bearerAuth": []}], operation["security"])
                    self.assertNotIn("x-target-security", operation)
                    for status in ["400", "401", "403"]:
                        self.assertIn(status, operation["responses"])

    def test_registration_accepts_valid_payloads(self):
        for kind in ["Absence", "Residence"]:
            self.assertFalse(self.errors(f"Temporary{kind}RegistrationRequest", self.registration(kind)))

    def test_registration_rejects_missing_blank_malformed_and_server_fields(self):
        for kind in ["Absence", "Residence"]:
            valid = self.registration(kind)
            invalid = []
            for field in valid:
                missing = copy.deepcopy(valid)
                del missing[field]
                invalid.append(missing)
            for field, value in [
                ("personId", "bad-uuid"),
                ("startDate", "2026-02-30"),
                ("expectedEndDate", "20/11/2026"),
                ("reason", " \t\n"),
                ("reason", ""),
                ("destination" if kind == "Absence" else "previousLocation", "  "),
                ("status", "ENDED"),
                ("actualEndDate", "2026-11-15"),
                ("cancelledAt", "2026-11-09T08:00:00Z"),
                ("createdAt", "2026-11-09T08:00:00Z"),
                ("reason", None),
            ]:
                invalid.append({**valid, field: value})
            for payload in invalid:
                with self.subTest(kind=kind, payload=payload):
                    self.assertTrue(self.errors(f"Temporary{kind}RegistrationRequest", payload))

    def test_update_is_a_partial_patch_for_registered_records(self):
        for plural, kind, place in [
            ("absences", "Absence", "destination"),
            ("residences", "Residence", "previousLocation"),
        ]:
            operation = self.spec["paths"][f"/api/v1/temporary-{plural}/{{id}}"]["patch"]
            self.assertEqual(f"updateTemporary{kind}", operation["operationId"])
            self.assertEqual([{"bearerAuth": []}], operation["security"])
            for status in ["200", "400", "401", "403", "404", "409", "422"]:
                self.assertIn(status, operation["responses"])
            schema = f"Temporary{kind}UpdateRequest"
            self.assertFalse(self.errors(schema, {"reason": "Đổi lịch"}))
            self.assertFalse(self.errors(schema, {"expectedEndDate": "2026-11-25", place: "Huế"}))
            self.assertTrue(self.errors(schema, {}), "at least one field is required")
            self.assertTrue(self.errors(schema, {"reason": "  "}), "blank text is rejected")
            for forbidden in ["personId", "householdId", "apartmentId", "status", "id", "actualEndDate"]:
                with self.subTest(kind=kind, field=forbidden):
                    self.assertTrue(self.errors(schema, {"reason": "x", forbidden: "x"}))

    def test_end_request_requires_date_and_rejects_status_override(self):
        self.assertFalse(self.errors("TemporaryRecordEndRequest", {"actualEndDate": "2026-11-15"}))
        for payload in [{}, {"actualEndDate": None}, {"actualEndDate": "yesterday"},
                        {"actualEndDate": "2026-11-15", "status": "CANCELLED"}]:
            self.assertTrue(self.errors("TemporaryRecordEndRequest", payload))

    def test_response_lifecycle_combinations(self):
        for kind in ["Absence", "Residence"]:
            schema = f"Temporary{kind}Response"
            for status in ["REGISTERED", "ENDED", "CANCELLED"]:
                valid = self.record(kind, status)
                self.assertFalse(self.errors(schema, valid))
                for actual_end in [False, True]:
                    for cancelled in [False, True]:
                        payload = self.record(kind)
                        payload["status"] = status
                        if actual_end:
                            payload["actualEndDate"] = "2026-11-15"
                        if cancelled:
                            payload["cancelledAt"] = "2026-11-09T08:00:00Z"
                        expected = (actual_end, cancelled) == {
                            "REGISTERED": (False, False),
                            "ENDED": (True, False),
                            "CANCELLED": (False, True),
                        }[status]
                        with self.subTest(kind=kind, status=status, end=actual_end, cancel=cancelled):
                            self.assertEqual(expected, not self.errors(schema, payload))
            for changes in [{"status": "ACTIVE"}, {"status": "ENDED", "actualEndDate": None},
                            {"status": "CANCELLED", "cancelledAt": None}]:
                self.assertTrue(self.errors(schema, {**self.record(kind), **changes}))

    def test_lists_use_flat_metadata_and_validate_items(self):
        for kind in ["Absence", "Residence"]:
            schema = f"Temporary{kind}ListResponse"
            metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
            self.assertFalse(self.errors(schema, {**metadata, "items": []}))
            populated = {**metadata, "totalElements": 1, "totalPages": 1, "items": [self.record(kind)]}
            self.assertFalse(self.errors(schema, populated))
            self.assertTrue(self.errors(schema, {"items": [], "page": metadata}))
            self.assertTrue(self.errors(schema, {**populated, "items": [{}]}))
            for changes in [{"page": -1}, {"size": 0}, {"size": 101}, {"totalElements": -1}]:
                self.assertTrue(self.errors(schema, {**populated, **changes}))


if __name__ == "__main__":
    unittest.main()

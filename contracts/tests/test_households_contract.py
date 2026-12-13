"""Validate C2 household contract payloads against contracts/openapi.yaml."""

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


class HouseholdsContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = yaml.load(
            CONTRACT.read_text(encoding="utf-8"), Loader=UniqueKeyLoader
        )

    def errors(self, schema, payload):
        validator = Draft202012Validator(
            {
                "$ref": f"#/components/schemas/{schema}",
                "components": self.spec["components"],
            },
            format_checker=FormatChecker(),
        )
        return list(validator.iter_errors(payload))

    def create_request(self):
        return {
            "headPersonId": "019ac400-0000-7000-8000-000000000001",
            "startDate": "2026-11-01",
            "memberPersonIds": [
                "019ac400-0000-7000-8000-000000000002",
                "019ac400-0000-7000-8000-000000000003",
            ],
        }

    def member_record(self, ended=False, is_head=False):
        record = {
            "id": "019ac400-0000-7000-8000-000000000020",
            "householdId": "019ac400-0000-7000-8000-000000000010",
            "personId": "019ac400-0000-7000-8000-000000000001",
            "fullName": "Nguyễn Văn An",
            "isCurrentHead": is_head,
            "startDate": "2026-11-01",
            "createdAt": "2026-11-01T01:00:00Z",
        }
        if ended:
            record["endDate"] = "2026-12-01"
        return record

    def household_record(self, status="ACTIVE"):
        record = {
            "id": "019ac400-0000-7000-8000-000000000010",
            "status": status,
            "activeMemberCount": 1 if status == "ACTIVE" else 0,
            "createdAt": "2026-11-01T01:00:00Z",
            "updatedAt": "2026-11-01T01:00:00Z",
        }
        if status == "ACTIVE":
            record["currentHead"] = {
                "termId": "019ac400-0000-7000-8000-000000000030",
                "personId": "019ac400-0000-7000-8000-000000000001",
                "fullName": "Nguyễn Văn An",
                "startDate": "2026-11-01",
            }
        else:
            record["closedAt"] = "2026-12-01T03:00:00Z"
            record["closeReason"] = "All household members moved out."
        return record

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_documented_examples_match_schemas(self):
        for name, schema in self.spec["components"]["schemas"].items():
            if name.startswith(("Household", "ClosedHousehold")):
                for example in schema.get("examples", []):
                    with self.subTest(schema=name, example=example):
                        self.assertFalse(self.errors(name, example))

    def test_operations_security_errors_and_filters(self):
        collection = self.spec["paths"]["/api/v1/households"]
        expected_household_filters = {
            "page",
            "size",
            "sort",
            "q",
            "status",
            "apartmentId",
            "headPersonId",
            "memberPersonId",
        }
        actual_household_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in collection["get"]["parameters"]
        }
        self.assertEqual(expected_household_filters, actual_household_filters)

        members = self.spec["paths"]["/api/v1/households/{id}/members"]
        expected_member_filters = {
            "page",
            "size",
            "sort",
            "status",
            "personId",
            "dateFrom",
            "dateTo",
        }
        actual_member_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in members["get"]["parameters"]
        }
        self.assertEqual(expected_member_filters, actual_member_filters)

        expected_operations = [
            ("/api/v1/households", "get", "listHouseholds"),
            ("/api/v1/households", "post", "createHousehold"),
            ("/api/v1/households/{id}", "get", "getHousehold"),
            ("/api/v1/households/{id}/members", "get", "listHouseholdMembers"),
            ("/api/v1/households/{id}/members", "post", "addHouseholdMember"),
            ("/api/v1/households/{id}/members/{memberId}/end", "post", "endHouseholdMember"),
            ("/api/v1/households/{id}/head-history", "get", "listHouseholdHeadHistory"),
            ("/api/v1/households/{id}/head/transfer", "post", "transferHouseholdHead"),
            ("/api/v1/households/{id}/close", "post", "closeHousehold"),
        ]
        for path, method, operation_id in expected_operations:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation_id):
                self.assertEqual(operation_id, operation["operationId"])
                self.assertEqual([{"bearerAuth": []}], operation["security"])
                self.assertNotIn("x-target-security", operation)
                for status in ["400", "401", "403"]:
                    self.assertIn(status, operation["responses"])
                unauthenticated = operation["responses"]["401"]["$ref"].split("/")[-1]
                self.assertNotIn(
                    "Target after A6",
                    self.spec["components"]["responses"][unauthenticated]["description"],
                )

    def test_create_household_request_validation(self):
        valid = self.create_request()
        self.assertFalse(self.errors("HouseholdCreateRequest", valid))
        minimal = copy.deepcopy(valid)
        del minimal["memberPersonIds"]
        self.assertFalse(self.errors("HouseholdCreateRequest", minimal))

        duplicate_members = {
            **valid,
            "memberPersonIds": [
                "019ac400-0000-7000-8000-000000000002",
                "019ac400-0000-7000-8000-000000000002",
            ],
        }
        for payload in [
            {},
            {"headPersonId": valid["headPersonId"]},
            {"startDate": valid["startDate"]},
            {**valid, "headPersonId": "bad-uuid"},
            {**valid, "startDate": "2026-02-30"},
            {**valid, "closedAt": "2026-11-01T00:00:00Z"},
            duplicate_members,
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("HouseholdCreateRequest", payload))

    def test_member_and_head_and_close_requests(self):
        self.assertFalse(
            self.errors(
                "HouseholdMemberAddRequest",
                {
                    "personId": "019ac400-0000-7000-8000-000000000004",
                    "startDate": "2026-11-15",
                },
            )
        )
        self.assertFalse(
            self.errors(
                "HouseholdMemberAddRequest",
                {
                    "personId": "019ac400-0000-7000-8000-000000000004",
                    "startDate": "2026-11-15",
                    "endPriorMembership": True,
                },
            )
        )
        for payload in [
            {},
            {"personId": "019ac400-0000-7000-8000-000000000004", "startDate": "15/11/2026"},
            {"personId": "019ac400-0000-7000-8000-000000000004", "startDate": "2026-11-15", "endDate": "2026-12-01"},
        ]:
            self.assertTrue(self.errors("HouseholdMemberAddRequest", payload))

        self.assertFalse(
            self.errors("HouseholdMemberEndRequest", {"endDate": "2026-12-01"})
        )
        for payload in [{}, {"endDate": None}, {"endDate": "2026-12-01", "extra": 1}]:
            self.assertTrue(self.errors("HouseholdMemberEndRequest", payload))

        self.assertFalse(
            self.errors(
                "HouseholdHeadTransferRequest",
                {
                    "newHeadPersonId": "019ac400-0000-7000-8000-000000000002",
                    "effectiveDate": "2026-12-01",
                },
            )
        )
        for payload in [{}, {"newHeadPersonId": "bad-uuid", "effectiveDate": "2026-12-01"}]:
            self.assertTrue(self.errors("HouseholdHeadTransferRequest", payload))

        self.assertFalse(
            self.errors("HouseholdCloseRequest", {"closeReason": "Moved out"})
        )
        for payload in [{}, {"closeReason": ""}, {"closeReason": "   "}, {"closeReason": None}]:
            self.assertTrue(self.errors("HouseholdCloseRequest", payload))

    def test_household_response_lifecycle_combinations(self):
        self.assertFalse(self.errors("HouseholdResponse", self.household_record("ACTIVE")))
        self.assertFalse(self.errors("HouseholdResponse", self.household_record("CLOSED")))
        self.assertFalse(
            self.errors(
                "HouseholdDetailResponse",
                {**self.household_record("ACTIVE"), "members": [self.member_record(is_head=True)]},
            )
        )
        self.assertFalse(
            self.errors(
                "ClosedHouseholdMemberResponse",
                self.member_record(ended=True),
            )
        )
        self.assertTrue(
            self.errors("ClosedHouseholdMemberResponse", self.member_record(ended=False))
        )
        for invalid in [
            {**self.household_record("ACTIVE"), "closedAt": "2026-12-01T03:00:00Z"},
            {**self.household_record("ACTIVE"), "closeReason": "Invalid"},
            {**self.household_record("CLOSED"), "activeMemberCount": 1},
            {
                "id": "019ac400-0000-7000-8000-000000000010",
                "status": "CLOSED",
                "activeMemberCount": 0,
                "createdAt": "2026-11-01T01:00:00Z",
                "updatedAt": "2026-12-01T03:00:00Z",
            },
        ]:
            self.assertTrue(self.errors("HouseholdResponse", invalid))

    def test_lists_use_flat_metadata_and_validate_items(self):
        metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
        for schema, item in [
            ("HouseholdListResponse", self.household_record("ACTIVE")),
            ("HouseholdMemberListResponse", self.member_record()),
        ]:
            self.assertFalse(self.errors(schema, {**metadata, "items": []}))
            populated = {**metadata, "totalElements": 1, "totalPages": 1, "items": [item]}
            self.assertFalse(self.errors(schema, populated))
            self.assertTrue(self.errors(schema, {"items": [], "page": metadata}))
            self.assertTrue(self.errors(schema, {**populated, "items": [{}]}))


    def test_prior_membership_date_ordering_is_422_not_409(self):
        operation = self.spec["paths"]["/api/v1/households/{id}/members"]["post"]
        description = " ".join(operation["description"].split())
        self.assertIn("returns 422 VALIDATION_FAILED", description)
        self.assertNotIn("the prior startDate, or historical", description)
        self.assertIn(
            "prior open membership startDate is not before startDate",
            operation["responses"]["422"]["description"],
        )
        self.assertNotIn(
            "startDate", operation["responses"]["409"]["description"]
        )


if __name__ == "__main__":
    unittest.main()

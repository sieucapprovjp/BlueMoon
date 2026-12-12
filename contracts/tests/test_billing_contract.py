"""Validate the E2 billing-cycle and mandatory-charge contract payloads."""

import unittest
from pathlib import Path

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


class BillingContractTest(unittest.TestCase):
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

    def rate_snapshot(self, fee_code="SERVICE_FEE", rate=8500):
        return {
            "feeCode": fee_code,
            "feeRateId": "019ac400-0000-7000-8000-000000000001",
            "rateVndPerSquareMeter": rate,
            "effectiveFrom": "2027-01-01",
        }

    def preview(self):
        return {
            "month": "2027-01-01",
            "dueDate": "2027-01-15",
            "rates": [
                self.rate_snapshot(),
                self.rate_snapshot("MANAGEMENT_FEE", 9000),
            ],
            "totals": [
                {
                    "feeCode": "SERVICE_FEE",
                    "chargeCount": 1,
                    "totalAmountDue": 425850,
                }
            ],
            "apartments": [
                {
                    "apartmentId": "019ac400-0000-7000-8000-000000000010",
                    "apartmentCode": "A-0101",
                    "ownerPersonId": "019ac400-0000-7000-8000-000000000020",
                    "areaSquareMeters": 50.1,
                    "charges": [
                        {
                            "feeCode": "SERVICE_FEE",
                            "feeRateId": "019ac400-0000-7000-8000-000000000001",
                            "rateVndPerSquareMeter": 8500,
                            "amountDue": 425850,
                        }
                    ],
                    "totalAmountDue": 425850,
                }
            ],
            "warnings": [
                {
                    "code": "APARTMENT_WITHOUT_OWNER",
                    "apartmentId": "019ac400-0000-7000-8000-000000000011",
                    "apartmentCode": "A-0102",
                }
            ],
        }

    def charge(self, status="ACTIVE", payment_status="UNPAID"):
        return {
            "id": "019ac400-0000-7000-8000-000000000030",
            "billingCycleId": "019ac400-0000-7000-8000-000000000040",
            "billingMonth": "2027-01-01",
            "dueDate": "2027-01-15",
            "apartmentId": "019ac400-0000-7000-8000-000000000010",
            "apartmentCode": "A-0101",
            "ownerPersonId": "019ac400-0000-7000-8000-000000000020",
            "feeRateId": "019ac400-0000-7000-8000-000000000001",
            "feeCode": "SERVICE_FEE",
            "areaSquareMeters": 50.1,
            "rateVndPerSquareMeter": 8500,
            "amountDue": 425850,
            "lifecycleStatus": status,
            "paymentStatus": payment_status,
            "paidAmount": 0,
            "outstandingAmount": 425850,
            "createdAt": "2027-01-05T00:00:00Z",
        }

    def cycle(self):
        return {
            "id": "019ac400-0000-7000-8000-000000000040",
            "billingMonth": "2027-01-01",
            "dueDate": "2027-01-15",
            "confirmedAt": "2027-01-05T00:00:00Z",
            "chargeCount": 20,
            "totalAmountDue": 8500000,
        }

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_operations_security_and_filters(self):
        expected = [
            ("/api/v1/billing-cycles/preview", "get", "previewBillingCycle"),
            ("/api/v1/billing-cycles", "get", "listBillingCycles"),
            ("/api/v1/billing-cycles", "post", "confirmBillingCycle"),
            ("/api/v1/billing-cycles/{id}", "get", "getBillingCycle"),
            ("/api/v1/mandatory-charges", "get", "listMandatoryCharges"),
            ("/api/v1/mandatory-charges/{id}", "get", "getMandatoryCharge"),
            (
                "/api/v1/mandatory-charges/{id}/void",
                "post",
                "voidMandatoryCharge",
            ),
            (
                "/api/v1/mandatory-charges/{id}/replacement",
                "post",
                "createReplacementCharge",
            ),
        ]
        for path, method, operation_id in expected:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation_id):
                self.assertEqual(operation_id, operation["operationId"])
                self.assertEqual([], operation["security"])
                self.assertEqual(
                    [{"bearerAuth": []}], operation["x-target-security"]
                )
                for status in ["400", "401", "403"]:
                    self.assertIn(status, operation["responses"])

        cycle_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in self.spec["paths"]["/api/v1/billing-cycles"]["get"][
                "parameters"
            ]
        }
        self.assertEqual(
            {"page", "size", "sort", "monthFrom", "monthTo"}, cycle_filters
        )

        charge_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in self.spec["paths"]["/api/v1/mandatory-charges"]["get"][
                "parameters"
            ]
        }
        self.assertEqual(
            {
                "page",
                "size",
                "sort",
                "billingMonth",
                "feeCode",
                "status",
                "paymentStatus",
            },
            charge_filters,
        )

    def test_conflict_and_validation_responses(self):
        expected = [
            ("/api/v1/billing-cycles/preview", "get", ["409", "422"]),
            ("/api/v1/billing-cycles", "get", ["422"]),
            ("/api/v1/billing-cycles", "post", ["409", "422"]),
            ("/api/v1/billing-cycles/{id}", "get", ["404"]),
            ("/api/v1/mandatory-charges", "get", ["422"]),
            ("/api/v1/mandatory-charges/{id}", "get", ["404"]),
            ("/api/v1/mandatory-charges/{id}/void", "post", ["404", "409", "422"]),
            (
                "/api/v1/mandatory-charges/{id}/replacement",
                "post",
                ["404", "409"],
            ),
        ]
        for path, method, statuses in expected:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation["operationId"]):
                for status in statuses:
                    self.assertIn(status, operation["responses"])

    def test_confirmation_is_idempotent(self):
        confirm = self.spec["paths"]["/api/v1/billing-cycles"]["post"]
        self.assertIn("200", confirm["responses"])
        self.assertIn("201", confirm["responses"])
        self.assertIn(
            "idempotent", confirm["description"].lower()
        )
        self.assertIn(
            "APARTMENT_WITHOUT_OWNER", confirm["responses"]["409"]["description"]
        )

    def test_preview_payload_shape(self):
        self.assertFalse(
            self.errors("BillingCyclePreviewResponse", self.preview())
        )
        without_owner = self.preview()
        del without_owner["apartments"][0]["ownerPersonId"]
        self.assertFalse(
            self.errors("BillingCyclePreviewResponse", without_owner)
        )
        for changes in [
            {"month": "2027-01-15"},
            {"dueDate": "15/01/2027"},
            {"warnings": [{"code": "UNKNOWN", "apartmentId": self.charge()["apartmentId"], "apartmentCode": "A-0101"}]},
            {"totals": [{"feeCode": "PARKING_FEE", "chargeCount": 1, "totalAmountDue": 1}]},
            {"status": "ACTIVE"},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "BillingCyclePreviewResponse", {**self.preview(), **changes}
                    )
                )

    def test_confirm_request_requires_month_and_due_date(self):
        valid = {"month": "2027-01-01", "dueDate": "2027-01-15"}
        self.assertFalse(self.errors("BillingCycleConfirmRequest", valid))
        for payload in [
            {},
            {"month": "2027-01-01"},
            {"dueDate": "2027-01-15"},
            {"month": None, "dueDate": "2027-01-15"},
            {"month": "2027-01-15", "dueDate": "2027-01-15"},
            {"month": "2027-01-01", "dueDate": "15/01/2027"},
            {**valid, "confirmedAt": "2027-01-05T00:00:00Z"},
            {**valid, "chargeCount": 1},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(
                    self.errors("BillingCycleConfirmRequest", payload)
                )

    def test_billing_cycle_response_and_list_shape(self):
        self.assertFalse(self.errors("BillingCycleResponse", self.cycle()))
        for changes in [
            {"billingMonth": "2027-02-15"},
            {"chargeCount": -1},
            {"totalAmountDue": -1},
            {"confirmedAt": "2027-01-05"},
            {"currency": "VND"},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "BillingCycleResponse", {**self.cycle(), **changes}
                    )
                )

        metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
        self.assertFalse(
            self.errors("BillingCycleListResponse", {**metadata, "items": []})
        )
        self.assertFalse(
            self.errors(
                "BillingCycleListResponse",
                {**metadata, "totalElements": 1, "totalPages": 1, "items": [self.cycle()]},
            )
        )
        self.assertTrue(
            self.errors("BillingCycleListResponse", {"items": [], "page": metadata})
        )
        self.assertTrue(
            self.errors("BillingCycleListResponse", {**metadata, "items": [{}]})
        )

    def test_charge_response_and_payment_states(self):
        for status in ["ACTIVE", "VOID"]:
            for payment_status in [
                "UNPAID",
                "PARTIALLY_PAID",
                "PAID",
                "OVERDUE",
            ]:
                with self.subTest(status=status, payment_status=payment_status):
                    self.assertFalse(
                        self.errors(
                            "MandatoryChargeResponse",
                            self.charge(status, payment_status),
                        )
                    )

        voided = {
            **self.charge("VOID", "UNPAID"),
            "replacesChargeId": "019ac400-0000-7000-8000-000000000031",
            "voidedAt": "2027-01-06T00:00:00Z",
            "voidReason": "Wrong area snapshot.",
        }
        self.assertFalse(self.errors("MandatoryChargeResponse", voided))

        for changes in [
            {"lifecycleStatus": "CANCELLED"},
            {"paymentStatus": "OPEN"},
            {"amountDue": 0},
            {"areaSquareMeters": 0},
            {"paidAmount": -1},
            {"outstandingAmount": -1},
            {"createdAt": "2027-01-05"},
            {"currency": "VND"},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "MandatoryChargeResponse", {**self.charge(), **changes}
                    )
                )

        metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
        self.assertFalse(
            self.errors("MandatoryChargeListResponse", {**metadata, "items": []})
        )
        self.assertFalse(
            self.errors(
                "MandatoryChargeListResponse",
                {**metadata, "totalElements": 1, "totalPages": 1, "items": [self.charge()]},
            )
        )
        self.assertTrue(
            self.errors("MandatoryChargeListResponse", {"items": [], "page": metadata})
        )
        self.assertTrue(
            self.errors("MandatoryChargeListResponse", {**metadata, "items": [{}]})
        )

    def test_void_request_requires_a_nonblank_reason(self):
        self.assertFalse(
            self.errors("ChargeVoidRequest", {"reason": "Wrong owner snapshot."})
        )
        for payload in [
            {},
            {"reason": ""},
            {"reason": "   "},
            {"reason": None},
            {"reason": "x", "voidedBy": "staff"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("ChargeVoidRequest", payload))


if __name__ == "__main__":
    unittest.main()

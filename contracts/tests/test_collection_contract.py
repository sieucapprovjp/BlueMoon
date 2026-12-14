"""Validate the E3 collection and E4 statistics contract payloads."""

import unittest
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker
from openapi_spec_validator import validate
import yaml


CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"

CHARGE_ID = "019ac400-0000-7000-8000-000000000031"
RECEIPT_ID = "019ac400-0000-7000-8000-000000000041"
ACCOUNT_ID = "019ac400-0000-7000-8000-000000000051"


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


class CollectionContractTest(unittest.TestCase):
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

    def allocation_request(self, amount=125501):
        return {"mandatoryChargeId": CHARGE_ID, "amount": amount}

    def payment_request(self):
        return {
            "totalAmount": 125501,
            "paymentMethod": "CASH",
            "payerName": "Nguyễn Văn An",
            "allocations": [self.allocation_request()],
        }

    def allocation(self):
        return {
            "id": "019ac400-0000-7000-8000-000000000061",
            "chargeFamily": "MANDATORY",
            "mandatoryChargeId": CHARGE_ID,
            "apartmentId": "019ac400-0000-7000-8000-000000000010",
            "apartmentCode": "A-0101",
            "serviceMonth": "2027-01-01",
            "billingMonth": "2027-01-01",
            "feeCode": "SERVICE_FEE",
            "amount": 125501,
        }

    def payment_receipt(self, status="EFFECTIVE"):
        receipt = {
            "id": RECEIPT_ID,
            "receiptNumber": "PAY-0000000001",
            "totalAmount": 125501,
            "paidAt": "2027-01-05T03:00:00Z",
            "paymentMethod": "BANK_TRANSFER",
            "payerName": "Nguyễn Văn An",
            "collectedBy": ACCOUNT_ID,
            "status": status,
            "allocations": [self.allocation()],
            "createdAt": "2027-01-05T03:00:01Z",
        }
        if status == "REVERSED":
            receipt["reversal"] = {
                "reason": "Entered the wrong amount.",
                "reversedAt": "2027-01-06T03:00:00Z",
                "reversedBy": ACCOUNT_ID,
            }
        return receipt

    def contribution_receipt(self, status="EFFECTIVE"):
        receipt = {
            "id": RECEIPT_ID,
            "receiptNumber": "CON-0000000001",
            "campaignId": "019ac400-0000-7000-8000-000000000071",
            "campaignName": "Quỹ khuyến học 2027",
            "householdId": "019ac400-0000-7000-8000-000000000081",
            "householdOccupancyId": "019ac400-0000-7000-8000-000000000091",
            "apartmentId": "019ac400-0000-7000-8000-000000000010",
            "apartmentCode": "A-0101",
            "amount": 200000,
            "paidAt": "2027-01-05T03:00:00Z",
            "paymentMethod": "CASH",
            "payerName": "Trần Thị Bình",
            "collectedBy": ACCOUNT_ID,
            "status": status,
            "createdAt": "2027-01-05T03:00:01Z",
        }
        if status == "REVERSED":
            receipt["reversal"] = {
                "reason": "Duplicate entry.",
                "reversedAt": "2027-01-06T03:00:00Z",
                "reversedBy": ACCOUNT_ID,
            }
        return receipt

    def test_contract_is_valid_openapi(self):
        validate(self.spec)

    def test_operations_and_security(self):
        expected = [
            ("/api/v1/payment-receipts", "get", "listPaymentReceipts"),
            ("/api/v1/payment-receipts", "post", "createPaymentReceipt"),
            ("/api/v1/payment-receipts/{id}", "get", "getPaymentReceipt"),
            ("/api/v1/payment-receipts/{id}/reverse", "post", "reversePaymentReceipt"),
            ("/api/v1/contribution-receipts", "get", "listContributionReceipts"),
            ("/api/v1/contribution-receipts", "post", "createContributionReceipt"),
            ("/api/v1/contribution-receipts/{id}", "get", "getContributionReceipt"),
            (
                "/api/v1/contribution-receipts/{id}/reverse",
                "post",
                "reverseContributionReceipt",
            ),
            (
                "/api/v1/statistics/mandatory-fees",
                "get",
                "getMandatoryFeeStatistics",
            ),
            (
                "/api/v1/statistics/contributions",
                "get",
                "getContributionStatistics",
            ),
        ]
        seen = set()
        for path, method, operation_id in expected:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation_id):
                self.assertEqual(operation_id, operation["operationId"])
                self.assertEqual([{"bearerAuth": []}], operation["security"])
                for status in ["400", "401", "403"]:
                    self.assertIn(status, operation["responses"])
                seen.add(operation_id)
        self.assertEqual(10, len(seen))

    def test_filters(self):
        def names(path):
            return {
                self.spec["components"]["parameters"][p["$ref"].split("/")[-1]][
                    "name"
                ]
                for p in self.spec["paths"][path]["get"]["parameters"]
            }

        self.assertEqual(
            {
                "page",
                "size",
                "sort",
                "receiptNumber",
                "paymentMethod",
                "status",
                "paidFrom",
                "paidTo",
            },
            names("/api/v1/payment-receipts"),
        )
        self.assertEqual(
            {
                "page",
                "size",
                "sort",
                "receiptNumber",
                "campaignId",
                "householdId",
                "paymentMethod",
                "status",
                "paidFrom",
                "paidTo",
            },
            names("/api/v1/contribution-receipts"),
        )
        self.assertEqual(
            {"monthFrom", "monthTo", "feeCode"},
            names("/api/v1/statistics/mandatory-fees"),
        )
        self.assertEqual(
            {"paidFrom", "paidTo", "campaignId"},
            names("/api/v1/statistics/contributions"),
        )

    def test_conflict_and_validation_responses(self):
        expected = [
            ("/api/v1/payment-receipts", "get", ["422"]),
            ("/api/v1/payment-receipts", "post", ["201", "409", "422"]),
            ("/api/v1/payment-receipts/{id}", "get", ["404"]),
            ("/api/v1/payment-receipts/{id}/reverse", "post", ["404", "409", "422"]),
            ("/api/v1/contribution-receipts", "get", ["422"]),
            ("/api/v1/contribution-receipts", "post", ["201", "409", "422"]),
            ("/api/v1/contribution-receipts/{id}", "get", ["404"]),
            (
                "/api/v1/contribution-receipts/{id}/reverse",
                "post",
                ["404", "409", "422"],
            ),
            ("/api/v1/statistics/mandatory-fees", "get", ["422"]),
            ("/api/v1/statistics/contributions", "get", ["422"]),
        ]
        for path, method, statuses in expected:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation["operationId"]):
                for status in statuses:
                    self.assertIn(status, operation["responses"])

        create = self.spec["paths"]["/api/v1/payment-receipts"]["post"]["responses"]
        self.assertIn("ALLOCATION_EXCEEDS_OUTSTANDING", create["409"]["description"])
        self.assertIn("CHARGE_NOT_PAYABLE", create["409"]["description"])
        self.assertIn("ALLOCATION_TOTAL_MISMATCH", create["422"]["description"])
        contribution = self.spec["paths"]["/api/v1/contribution-receipts"]["post"][
            "responses"
        ]
        self.assertIn("CAMPAIGN_NOT_ACTIVE", contribution["409"]["description"])
        self.assertIn(
            "CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD", contribution["422"]["description"]
        )
        self.assertIn(
            "CONTRIBUTION_OUTSIDE_OCCUPANCY", contribution["422"]["description"]
        )
        for path in [
            "/api/v1/payment-receipts/{id}/reverse",
            "/api/v1/contribution-receipts/{id}/reverse",
        ]:
            self.assertIn(
                "RECEIPT_ALREADY_REVERSED",
                self.spec["paths"][path]["post"]["responses"]["409"]["description"],
            )

    def test_payment_request_shape(self):
        valid = self.payment_request()
        self.assertFalse(self.errors("PaymentReceiptCreateRequest", valid))
        with_options = {
            **valid,
            "paidAt": "2027-01-05T03:00:00Z",
            "paymentMethod": "BANK_TRANSFER",
            "paymentReference": "FT27005123",
            "payerPersonId": "019ac400-0000-7000-8000-000000000021",
            "note": "Paid in two parts",
        }
        self.assertFalse(self.errors("PaymentReceiptCreateRequest", with_options))

        for allocation in [
            {"parkingChargeId": CHARGE_ID, "amount": 125501},
            {"utilityChargeId": CHARGE_ID, "amount": 125501},
        ]:
            with self.subTest(allocation=allocation):
                self.assertFalse(
                    self.errors(
                        "PaymentReceiptCreateRequest",
                        {**valid, "allocations": [allocation]},
                    )
                )
        self.assertFalse(
            self.errors(
                "PaymentReceiptCreateRequest",
                {
                    **valid,
                    "allocations": [
                        self.allocation_request(),
                        {"parkingChargeId": CHARGE_ID, "amount": 1},
                        {"utilityChargeId": CHARGE_ID, "amount": 1},
                    ],
                },
            )
        )

        for payload in [
            {},
            {k: v for k, v in valid.items() if k != "totalAmount"},
            {k: v for k, v in valid.items() if k != "payerName"},
            {k: v for k, v in valid.items() if k != "allocations"},
            {**valid, "allocations": []},
            {**valid, "allocations": [self.allocation_request(0)]},
            {**valid, "allocations": [{"mandatoryChargeId": CHARGE_ID}]},
            {
                **valid,
                "allocations": [
                    {
                        "mandatoryChargeId": CHARGE_ID,
                        "parkingChargeId": CHARGE_ID,
                        "amount": 1,
                    }
                ],
            },
            {**valid, "allocations": [{**self.allocation_request(), "extra": 1}]},
            {**valid, "totalAmount": 0},
            {**valid, "paymentMethod": "CARD"},
            {**valid, "payerName": "   "},
            {**valid, "paidAt": "2027-01-05"},
            {**valid, "receiptNumber": "PAY-0000000001"},
            {**valid, "collectedBy": ACCOUNT_ID},
            {**valid, "allocations": [self.allocation_request()] * 101},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("PaymentReceiptCreateRequest", payload))

    def test_payment_receipt_response_and_list(self):
        for status in ["EFFECTIVE", "REVERSED"]:
            with self.subTest(status=status):
                self.assertFalse(
                    self.errors("PaymentReceiptResponse", self.payment_receipt(status))
                )
        for changes in [
            {"receiptNumber": "CON-0000000001"},
            {"receiptNumber": "PAY-1"},
            {"status": "VOID"},
            {"allocations": []},
            {"totalAmount": 0},
            {"currency": "VND"},
            {"paidAt": "2027-01-05"},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "PaymentReceiptResponse", {**self.payment_receipt(), **changes}
                    )
                )

        metadata = {"page": 0, "size": 20, "totalElements": 1, "totalPages": 1}
        self.assertFalse(
            self.errors(
                "PaymentReceiptListResponse",
                {**metadata, "items": [self.payment_receipt()]},
            )
        )
        self.assertTrue(
            self.errors(
                "PaymentReceiptListResponse",
                {"page": metadata, "items": [self.payment_receipt()]},
            )
        )

    def test_reverse_request_requires_nonblank_reason(self):
        self.assertFalse(self.errors("ReceiptReverseRequest", {"reason": "Wrong"}))
        for payload in [{}, {"reason": ""}, {"reason": "  "}, {"reason": "x", "by": 1}]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("ReceiptReverseRequest", payload))

    def test_contribution_receipt_shapes(self):
        request = {
            "campaignId": "019ac400-0000-7000-8000-000000000071",
            "householdId": "019ac400-0000-7000-8000-000000000081",
            "amount": 200000,
            "paymentMethod": "CASH",
            "payerName": "Trần Thị Bình",
        }
        self.assertFalse(self.errors("ContributionReceiptCreateRequest", request))
        for payload in [
            {},
            {k: v for k, v in request.items() if k != "campaignId"},
            {k: v for k, v in request.items() if k != "householdId"},
            {**request, "amount": 0},
            {**request, "paymentMethod": "CARD"},
            {**request, "allocations": []},
            {**request, "household_occupancy_id": "x"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(
                    self.errors("ContributionReceiptCreateRequest", payload)
                )

        for status in ["EFFECTIVE", "REVERSED"]:
            with self.subTest(status=status):
                self.assertFalse(
                    self.errors(
                        "ContributionReceiptResponse", self.contribution_receipt(status)
                    )
                )
        for changes in [
            {"receiptNumber": "PAY-0000000001"},
            {"amount": 0},
            {"status": "VOID"},
            {"allocations": []},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "ContributionReceiptResponse",
                        {**self.contribution_receipt(), **changes},
                    )
                )

    def test_statistics_shapes(self):
        row = {
            "billingMonth": "2027-01-01",
            "feeCode": "SERVICE_FEE",
            "chargeCount": 2,
            "amountDue": 251002,
            "netCollected": 125501,
            "outstanding": 125501,
            "collectionRate": 0.5,
        }
        totals = {
            "amountDue": 251002,
            "netCollected": 125501,
            "outstanding": 125501,
            "collectionRate": 0.5,
        }
        response = {"items": [row], "totals": totals}
        self.assertFalse(self.errors("MandatoryFeeStatisticsResponse", response))

        nothing_due = {
            "items": [{**row, "amountDue": 0, "netCollected": 0, "outstanding": 0, "collectionRate": None}],
            "totals": {"amountDue": 0, "netCollected": 0, "outstanding": 0, "collectionRate": None},
        }
        self.assertFalse(self.errors("MandatoryFeeStatisticsResponse", nothing_due))

        for changes in [
            {"items": [{**row, "billingMonth": "2027-01-15"}], "totals": totals},
            {"items": [{**row, "feeCode": "PARKING_FEE"}], "totals": totals},
            {"items": [{**row, "collectionRate": 1.5}], "totals": totals},
            {"items": [{**row, "outstanding": -1}], "totals": totals},
            {"items": [row]},
            {"items": [row], "totals": totals, "page": 0},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors("MandatoryFeeStatisticsResponse", changes)
                )

        contribution = {
            "items": [
                {
                    "campaignId": "019ac400-0000-7000-8000-000000000071",
                    "campaignName": "Quỹ khuyến học 2027",
                    "campaignStatus": "ACTIVE",
                    "targetAmount": 5000000,
                    "receiptCount": 3,
                    "netAmount": 600000,
                }
            ],
            "totalNetAmount": 600000,
            "totalReceiptCount": 3,
        }
        self.assertFalse(self.errors("ContributionStatisticsResponse", contribution))
        for changes in [
            {"totalNetAmount": -1},
            {"items": [{**contribution["items"][0], "campaignStatus": "OPEN"}]},
            {"items": [{**contribution["items"][0], "receiptCount": -1}]},
            {"items": [{k: v for k, v in contribution["items"][0].items() if k != "netAmount"}]},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "ContributionStatisticsResponse", {**contribution, **changes}
                    )
                )


if __name__ == "__main__":
    unittest.main()

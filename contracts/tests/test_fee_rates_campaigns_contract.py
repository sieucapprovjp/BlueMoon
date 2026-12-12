"""Validate the E1 fee-rate and contribution-campaign contract payloads."""

import copy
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


class FeeRatesAndCampaignsContractTest(unittest.TestCase):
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

    def rate(self, fee_code="SERVICE_FEE", rate=2500):
        return {
            "feeCode": fee_code,
            "rateVndPerSquareMeter": rate,
            "effectiveFrom": "2027-01-01",
        }

    def campaign(self):
        return {
            "name": "Quỹ vì người nghèo",
            "description": "Ủng hộ hộ khó khăn",
            "startDate": "2027-01-01",
            "endDate": "2027-03-31",
            "targetAmount": 50000000,
            "suggestedAmount": 100000,
        }

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_operations_security_and_filters(self):
        expected = [
            ("/api/v1/fee-rates", "get", "listFeeRates"),
            ("/api/v1/fee-rates", "post", "createFeeRate"),
            ("/api/v1/fee-rates/{id}", "get", "getFeeRate"),
            ("/api/v1/fee-rates/{id}/close", "post", "closeFeeRate"),
            (
                "/api/v1/contribution-campaigns",
                "get",
                "listContributionCampaigns",
            ),
            (
                "/api/v1/contribution-campaigns",
                "post",
                "createContributionCampaign",
            ),
            (
                "/api/v1/contribution-campaigns/{id}",
                "get",
                "getContributionCampaign",
            ),
            (
                "/api/v1/contribution-campaigns/{id}",
                "put",
                "updateContributionCampaign",
            ),
            (
                "/api/v1/contribution-campaigns/{id}/activate",
                "post",
                "activateContributionCampaign",
            ),
            (
                "/api/v1/contribution-campaigns/{id}/close",
                "post",
                "closeContributionCampaign",
            ),
            (
                "/api/v1/contribution-campaigns/{id}/cancel",
                "post",
                "cancelContributionCampaign",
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

        fee_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in self.spec["paths"]["/api/v1/fee-rates"]["get"]["parameters"]
        }
        self.assertEqual(
            {"page", "size", "sort", "feeCode", "effectiveMonth"}, fee_filters
        )

        campaign_filters = {
            self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]["name"]
            for p in self.spec["paths"]["/api/v1/contribution-campaigns"]["get"][
                "parameters"
            ]
        }
        self.assertEqual(
            {"page", "size", "sort", "q", "status", "dateFrom", "dateTo"},
            campaign_filters,
        )

    def test_conflict_and_validation_responses(self):
        expected = [
            ("/api/v1/fee-rates", "get", ["422"]),
            ("/api/v1/fee-rates", "post", ["409", "422"]),
            ("/api/v1/fee-rates/{id}", "get", ["404"]),
            ("/api/v1/fee-rates/{id}/close", "post", ["404", "409", "422"]),
            ("/api/v1/contribution-campaigns", "get", ["422"]),
            ("/api/v1/contribution-campaigns", "post", ["422"]),
            ("/api/v1/contribution-campaigns/{id}", "get", ["404"]),
            ("/api/v1/contribution-campaigns/{id}", "put", ["404", "409", "422"]),
            ("/api/v1/contribution-campaigns/{id}/activate", "post", ["404", "409"]),
            ("/api/v1/contribution-campaigns/{id}/close", "post", ["404", "409"]),
            ("/api/v1/contribution-campaigns/{id}/cancel", "post", ["404", "409"]),
        ]
        for path, method, statuses in expected:
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation["operationId"]):
                for status in statuses:
                    self.assertIn(status, operation["responses"])

    def test_fee_rate_months_and_ranges(self):
        self.assertFalse(self.errors("FeeRateCreateRequest", self.rate()))
        self.assertFalse(self.errors("FeeRateCreateRequest", self.rate(rate=16500)))
        self.assertFalse(
            self.errors(
                "FeeRateCreateRequest",
                self.rate(fee_code="MANAGEMENT_FEE", rate=7000),
            )
        )
        for payload in [
            self.rate(rate=2499),
            self.rate(rate=16501),
            self.rate(fee_code="MANAGEMENT_FEE", rate=6999),
            self.rate(fee_code="PARKING_FEE"),
            {**self.rate(), "effectiveFrom": "2027-01-15"},
            {**self.rate(), "effectiveFrom": "2027-13-01"},
            {**self.rate(), "effectiveTo": "2027-02-15"},
            {**self.rate(), "effectiveFrom": None},
            {**self.rate(), "status": "ACTIVE"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("FeeRateCreateRequest", payload))

        self.assertFalse(
            self.errors(
                "FeeRateCreateRequest",
                {**self.rate(), "effectiveTo": "2027-07-01"},
            )
        )

    def test_fee_rate_close_requires_a_month_boundary(self):
        self.assertFalse(
            self.errors("FeeRateCloseRequest", {"effectiveTo": "2027-07-01"})
        )
        for payload in [
            {},
            {"effectiveTo": None},
            {"effectiveTo": "2027-07-15"},
            {"effectiveTo": "2027-07-01", "reason": "x"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("FeeRateCloseRequest", payload))

    def test_fee_rate_response_and_list_shape(self):
        record = {
            "id": "019ac400-0000-7000-8000-000000000001",
            "feeCode": "SERVICE_FEE",
            "rateVndPerSquareMeter": 8500,
            "effectiveFrom": "2027-01-01",
            "createdAt": "2026-12-12T00:00:00Z",
            "updatedAt": "2026-12-12T00:00:00Z",
        }
        self.assertFalse(self.errors("FeeRateResponse", record))
        self.assertFalse(
            self.errors(
                "FeeRateResponse", {**record, "effectiveTo": "2027-07-01"}
            )
        )
        for changes in [
            {"feeCode": "PARKING_FEE"},
            {"rateVndPerSquareMeter": 0},
            {"effectiveFrom": "2027-02-15"},
            {"effectiveTo": "07/2027"},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors("FeeRateResponse", {**record, **changes})
                )

        metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
        self.assertFalse(
            self.errors("FeeRateListResponse", {**metadata, "items": []})
        )
        self.assertFalse(
            self.errors(
                "FeeRateListResponse",
                {**metadata, "totalElements": 1, "totalPages": 1, "items": [record]},
            )
        )
        self.assertTrue(
            self.errors("FeeRateListResponse", {"items": [], "page": metadata})
        )
        self.assertTrue(
            self.errors("FeeRateListResponse", {**metadata, "items": [{}]})
        )

    def test_campaign_payload_constraints(self):
        self.assertFalse(
            self.errors("ContributionCampaignCreateRequest", self.campaign())
        )
        minimal = {
            "name": "Quỹ vì người nghèo",
            "startDate": "2027-01-01",
            "endDate": "2027-01-01",
        }
        self.assertFalse(
            self.errors("ContributionCampaignCreateRequest", minimal)
        )
        for payload in [
            {},
            {**minimal, "name": ""},
            {**minimal, "name": "   "},
            {**minimal, "startDate": "01/01/2027"},
            {**minimal, "endDate": None},
            {**self.campaign(), "targetAmount": 0},
            {**self.campaign(), "suggestedAmount": 0},
            {**self.campaign(), "status": "ACTIVE"},
            {**self.campaign(), "createdAt": "2026-12-12T00:00:00Z"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(
                    self.errors("ContributionCampaignCreateRequest", payload)
                )

        without_optional = copy.deepcopy(minimal)
        self.assertFalse(
            self.errors("ContributionCampaignCreateRequest", without_optional)
        )

    def test_campaign_response_and_list_shape(self):
        record = {
            "id": "019ac400-0000-7000-8000-000000000002",
            "name": "Quỹ vì người nghèo",
            "startDate": "2027-01-01",
            "endDate": "2027-03-31",
            "status": "DRAFT",
            "createdAt": "2026-12-12T00:00:00Z",
            "updatedAt": "2026-12-12T00:00:00Z",
        }
        for status in ["DRAFT", "ACTIVE", "CLOSED", "CANCELLED"]:
            with self.subTest(status=status):
                self.assertFalse(
                    self.errors(
                        "ContributionCampaignResponse",
                        {**record, "status": status},
                    )
                )
        for changes in [
            {"status": "OPEN"},
            {"name": "   "},
            {"startDate": "2027-02-30"},
            {"targetAmount": -1},
        ]:
            with self.subTest(changes=changes):
                self.assertTrue(
                    self.errors(
                        "ContributionCampaignResponse", {**record, **changes}
                    )
                )

        metadata = {"page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
        self.assertFalse(
            self.errors(
                "ContributionCampaignListResponse", {**metadata, "items": []}
            )
        )
        self.assertFalse(
            self.errors(
                "ContributionCampaignListResponse",
                {**metadata, "totalElements": 1, "totalPages": 1, "items": [record]},
            )
        )
        self.assertTrue(
            self.errors(
                "ContributionCampaignListResponse",
                {"items": [], "page": metadata},
            )
        )


if __name__ == "__main__":
    unittest.main()

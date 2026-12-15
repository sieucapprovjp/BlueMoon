"""Contract checks for the v2 vehicle, parking, utility, and resident APIs."""

import unittest
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker
from openapi_spec_validator import validate
import yaml


CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"
APARTMENT_ID = "019ac400-0000-7000-8000-000000000010"
HOUSEHOLD_ID = "019ac400-0000-7000-8000-000000000020"
OWNER_ID = "019ac400-0000-7000-8000-000000000030"


class V2ParkingUtilitiesContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))

    def errors(self, schema, payload):
        validator = Draft202012Validator(
            {
                "$ref": f"#/components/schemas/{schema}",
                "components": self.spec["components"],
            },
            format_checker=FormatChecker(),
        )
        return list(validator.iter_errors(payload))

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_operations_are_protected_and_expose_workflows(self):
        operations = {
            ("GET", "/api/v1/vehicles"): "listVehicles",
            ("POST", "/api/v1/vehicles"): "registerVehicle",
            ("POST", "/api/v1/vehicles/{id}/deregister"): "deregisterVehicle",
            ("POST", "/api/v1/vehicle-fee-rates"): "createVehicleFeeRate",
            ("POST", "/api/v1/parking-charges/preview"): "previewParkingCharges",
            ("POST", "/api/v1/parking-charges/confirm"): "confirmParkingCharges",
            ("POST", "/api/v1/parking-charges/{id}/replace"): "replaceParkingCharge",
            ("POST", "/api/v1/utility-notices"): "createUtilityNotice",
            ("POST", "/api/v1/utility-notices/{id}/replace"): "replaceUtilityNotice",
            ("GET", "/api/v1/utility-charges"): "listUtilityCharges",
            ("GET", "/api/v1/statistics/parking-fees"): "getParkingFeeStatistics",
            ("GET", "/api/v1/statistics/utility-charges"): "getUtilityChargeStatistics",
            ("GET", "/api/v1/resident/charges"): "getResidentCharges",
        }
        for (method, path), operation_id in operations.items():
            operation = self.spec["paths"][path][method.lower()]
            with self.subTest(path=path, method=method):
                self.assertEqual(operation_id, operation["operationId"])
                self.assertEqual([{"bearerAuth": []}], operation["security"])

        resident = self.spec["paths"]["/api/v1/resident/charges"]["get"]
        self.assertNotIn("parameters", resident)
        self.assertIn("current household", resident["description"])
        self.assertIn("201", self.spec["paths"]["/api/v1/parking-charges/confirm"]["post"]["responses"])
        self.assertIn("200", self.spec["paths"]["/api/v1/parking-charges/confirm"]["post"]["responses"])
        self.assertIn("200", self.spec["paths"]["/api/v1/utility-notices"]["post"]["responses"])

    def test_vehicle_registration_and_rate_payloads(self):
        request = {
            "householdId": HOUSEHOLD_ID,
            "plateNumber": "  51a-123.45 ",
            "vehicleType": "MOTORCYCLE",
            "startDate": "2027-01-01",
        }
        self.assertFalse(self.errors("VehicleRegisterRequest", request))
        for payload in [
            {**request, "vehicleType": "BICYCLE"},
            {**request, "plateNumber": "   "},
            {key: value for key, value in request.items() if key != "householdId"},
            {**request, "unexpected": True},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("VehicleRegisterRequest", payload))

        rate = {
            "feeCode": "CAR_PARKING",
            "rateVndPerVehicle": 1200000,
            "effectiveFrom": "2027-01-01",
            "effectiveTo": "2028-01-01",
        }
        self.assertFalse(self.errors("VehicleFeeRateCreateRequest", rate))
        self.assertTrue(
            self.errors(
                "VehicleFeeRateCreateRequest",
                {**rate, "rateVndPerVehicle": 0},
            )
        )

    def test_parking_preview_confirm_and_replacement_payloads(self):
        month = {"billingMonth": "2027-01-01"}
        self.assertFalse(self.errors("ParkingChargeMonthRequest", month))
        self.assertTrue(
            self.errors("ParkingChargeMonthRequest", {"billingMonth": "2027-01-15"})
        )
        self.assertFalse(
            self.errors("ChargeVoidRequest", {"reason": "Correcting the registration."})
        )
        self.assertTrue(self.errors("ChargeVoidRequest", {"reason": "  "}))

        preview = {
            "billingMonth": "2027-01-01",
            "items": [
                {
                    "apartmentId": APARTMENT_ID,
                    "apartmentCode": "A-0101",
                    "ownerPersonId": OWNER_ID,
                    "vehicleId": "019ac400-0000-7000-8000-000000000040",
                    "vehicleRegistrationId": "019ac400-0000-7000-8000-000000000050",
                    "plateNumber": "51A12345",
                    "vehicleType": "MOTORCYCLE",
                    "feeCode": "MOTORCYCLE_PARKING",
                    "rateVndPerVehicle": 70000,
                    "amountDue": 70000,
                }
            ],
            "vehicleCount": 1,
            "totalAmountDue": 70000,
            "warnings": [],
        }
        self.assertFalse(self.errors("ParkingChargePreviewResponse", preview))
        self.assertTrue(
            self.errors(
                "ParkingChargePreviewResponse",
                {key: value for key, value in preview.items() if key != "warnings"},
            )
        )

        ownerless_row = {
            key: value for key, value in preview["items"][0].items() if key != "ownerPersonId"
        }
        ownerless = {
            **preview,
            "items": [ownerless_row],
            "warnings": [
                {
                    "code": "APARTMENT_WITHOUT_OWNER",
                    "apartmentId": APARTMENT_ID,
                    "apartmentCode": "A-0101",
                }
            ],
        }
        self.assertFalse(self.errors("ParkingChargePreviewResponse", ownerless))
        preview_operation = self.spec["paths"]["/api/v1/parking-charges/preview"]["post"]
        self.assertNotIn("APARTMENT_WITHOUT_OWNER", preview_operation["responses"]["409"]["description"])
        self.assertIn(
            "APARTMENT_WITHOUT_OWNER",
            self.spec["paths"]["/api/v1/parking-charges/confirm"]["post"]["responses"]["409"]["description"],
        )

        description = self.spec["paths"]["/api/v1/parking-charges/confirm"]["post"]["description"]
        self.assertIn("confirmed mandatory billing cycle", description)
        self.assertIn("without proration", description)

    def test_utility_metering_and_replacement_contract(self):
        electricity = {
            "apartmentId": APARTMENT_ID,
            "utilityType": "ELECTRICITY",
            "serviceMonth": "2027-01-01",
            "provider": "EVN",
            "amount": 425000,
            "readingFrom": 1200,
            "readingTo": 1450,
        }
        internet = {
            "apartmentId": APARTMENT_ID,
            "utilityType": "INTERNET",
            "serviceMonth": "2027-01-01",
            "provider": "Provider",
            "amount": 200000,
        }
        self.assertFalse(self.errors("UtilityNoticeCreateRequest", electricity))
        self.assertFalse(self.errors("UtilityNoticeCreateRequest", internet))
        for invalid in [
            {key: value for key, value in electricity.items() if key != "readingTo"},
            {**internet, "readingFrom": 1, "readingTo": 2},
            {**electricity, "utilityType": "GAS"},
        ]:
            with self.subTest(payload=invalid):
                self.assertTrue(self.errors("UtilityNoticeCreateRequest", invalid))

        replacement = {**electricity, "reason": "Corrected provider statement."}
        self.assertFalse(self.errors("UtilityNoticeReplaceRequest", replacement))
        self.assertTrue(
            self.errors(
                "UtilityNoticeReplaceRequest",
                {key: value for key, value in replacement.items() if key != "reason"},
            )
        )

        void_description = self.spec["paths"]["/api/v1/utility-notices/{id}/void"]["post"]["description"]
        self.assertIn("atomically", void_description)
        self.assertIn("cannot be voided independently", void_description)

    def test_resident_charges_are_informational(self):
        item = {
            "chargeFamily": "PARKING",
            "serviceMonth": "2027-01-01",
            "apartmentId": APARTMENT_ID,
            "apartmentCode": "A-0101",
            "vehicleType": "CAR",
            "plateNumber": "51A12345",
            "amountDue": 1200000,
            "amountCollected": 0,
            "outstanding": 1200000,
            "paymentStatus": "UNPAID",
            "informational": True,
        }
        self.assertFalse(self.errors("ResidentChargeItem", item))
        self.assertTrue(
            self.errors("ResidentChargeItem", {**item, "informational": False})
        )
        self.assertTrue(
            self.errors(
                "ResidentChargesResponse",
                {
                    "householdId": HOUSEHOLD_ID,
                    "parkingCharges": [item],
                    "utilityCharges": [],
                    "otherHouseholdId": "not-allowed",
                },
            )
        )


if __name__ == "__main__":
    unittest.main()

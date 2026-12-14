"""Validate the v2.0 vehicle, parking, utility, multi-family receipt, and statistics contract."""

import re
import unittest
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker
from openapi_spec_validator import validate
import yaml

CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"
METHODS = {"get", "post", "put", "patch", "delete"}

ID = "019ac400-0000-7000-8000-000000000031"
ID2 = "019ac400-0000-7000-8000-000000000032"
ID3 = "019ac400-0000-7000-8000-000000000033"
TS = "2027-01-05T03:00:00Z"

OPERATIONS = {
    ("/api/v1/vehicles", "get"): "listVehicles",
    ("/api/v1/vehicles", "post"): "registerVehicle",
    ("/api/v1/vehicles/{id}", "get"): "getVehicle",
    ("/api/v1/vehicles/{id}", "patch"): "updateVehicle",
    ("/api/v1/vehicles/{id}/deregister", "post"): "deregisterVehicle",
    ("/api/v1/vehicle-fee-rates", "get"): "listVehicleFeeRates",
    ("/api/v1/vehicle-fee-rates", "post"): "createVehicleFeeRate",
    ("/api/v1/vehicle-fee-rates/{id}/close", "post"): "closeVehicleFeeRate",
    ("/api/v1/parking-charges/preview", "get"): "previewParkingCharges",
    ("/api/v1/parking-charges", "get"): "listParkingCharges",
    ("/api/v1/parking-charges", "post"): "confirmParkingCharges",
    ("/api/v1/parking-charges/{id}", "get"): "getParkingCharge",
    ("/api/v1/parking-charges/{id}/void", "post"): "voidParkingCharge",
    ("/api/v1/parking-charges/{id}/replacement", "post"): "createReplacementParkingCharge",
    ("/api/v1/utility-notices", "get"): "listUtilityNotices",
    ("/api/v1/utility-notices", "post"): "createUtilityNotice",
    ("/api/v1/utility-notices/{id}", "get"): "getUtilityNotice",
    ("/api/v1/utility-notices/{id}/void", "post"): "voidUtilityNotice",
    ("/api/v1/utility-charges", "get"): "listUtilityCharges",
    ("/api/v1/utility-charges/{id}", "get"): "getUtilityCharge",
    ("/api/v1/statistics/parking-fees", "get"): "getParkingFeeStatistics",
    ("/api/v1/statistics/utility-charges", "get"): "getUtilityChargeStatistics",
}


class V2ContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))

    def errors(self, schema, payload):
        validator = Draft202012Validator(
            {"$ref": f"#/components/schemas/{schema}", "components": self.spec["components"]},
            format_checker=FormatChecker(),
        )
        return list(validator.iter_errors(payload))

    def assertValid(self, schema, payload):
        self.assertEqual([], self.errors(schema, payload))

    def assertInvalid(self, schema, payload):
        self.assertTrue(self.errors(schema, payload), f"{schema} accepted {payload}")

    def test_contract_is_a_valid_openapi_document(self):
        validate(self.spec)

    def test_every_v2_operation_is_declared_secured_and_unique(self):
        ids = {op["operationId"] for item in self.spec["paths"].values()
               for m, op in item.items() if m in METHODS}
        total = sum(1 for item in self.spec["paths"].values() for m in item if m in METHODS)
        self.assertEqual(total, len(ids), "operationIds must stay unique")
        for (path, method), operation_id in OPERATIONS.items():
            operation = self.spec["paths"][path][method]
            with self.subTest(operation=operation_id):
                self.assertEqual(operation_id, operation["operationId"])
                self.assertEqual([{"bearerAuth": []}], operation["security"])
                for status in ("400", "401", "403"):
                    self.assertIn(status, operation["responses"])

    def test_post_operations_with_a_body_declare_conflict_or_validation(self):
        for path, method in [("/api/v1/vehicles", "post"), ("/api/v1/utility-notices", "post"),
                             ("/api/v1/parking-charges", "post"), ("/api/v1/vehicle-fee-rates", "post")]:
            responses = self.spec["paths"][path][method]["responses"]
            with self.subTest(path=path):
                self.assertIn("409", responses)
                self.assertIn("422", responses)

    def test_confirm_declares_created_and_idempotent_replay(self):
        responses = self.spec["paths"]["/api/v1/parking-charges"]["post"]["responses"]
        self.assertIn("200", responses)
        self.assertIn("201", responses)

    def test_list_operations_support_pagination_and_sorting(self):
        for path in ["/api/v1/vehicles", "/api/v1/vehicle-fee-rates", "/api/v1/parking-charges",
                     "/api/v1/utility-notices", "/api/v1/utility-charges"]:
            refs = [p.get("$ref") for p in self.spec["paths"][path]["get"]["parameters"]]
            with self.subTest(path=path):
                for name in ("Page", "Size", "Sort"):
                    self.assertIn(f"#/components/parameters/{name}", refs)

    def test_vehicle_filters_cover_household_apartment_type_and_status(self):
        names = {p["name"] for p in self.spec["paths"]["/api/v1/vehicles"]["get"]["parameters"] if "name" in p}
        self.assertTrue({"householdId", "apartmentId", "vehicleType", "status", "activeOn", "plate"} <= names)

    def test_no_parking_rate_amount_is_fixed_in_the_contract(self):
        rate = self.spec["components"]["schemas"]["VehicleFeeRateCreateRequest"]["properties"]["rateVndPerVehicle"]
        for key in ("const", "enum", "default", "maximum"):
            self.assertNotIn(key, rate)
        self.assertEqual(["feeCode", "rateVndPerVehicle", "effectiveFrom"],
                         self.spec["components"]["schemas"]["VehicleFeeRateCreateRequest"]["required"])

    def test_fee_codes_are_separate_from_mandatory_fee_codes(self):
        schemas = self.spec["components"]["schemas"]
        self.assertEqual(["MOTORCYCLE_PARKING", "CAR_PARKING"], schemas["ParkingFeeCode"]["enum"])
        self.assertEqual(["SERVICE_FEE", "MANAGEMENT_FEE"], schemas["FeeCode"]["enum"])
        self.assertEqual(["ELECTRICITY", "WATER", "INTERNET"], schemas["UtilityType"]["enum"])

    def test_vehicle_requests(self):
        ok = {"plateNumber": "59-A1 123.45", "vehicleType": "MOTORCYCLE", "householdId": ID, "startDate": "2027-01-01"}
        self.assertValid("VehicleRegisterRequest", ok)
        self.assertValid("VehicleRegisterRequest", {**ok, "description": "Honda Wave"})
        for bad in [{**ok, "vehicleType": "TRUCK"}, {**ok, "extra": 1}, {k: v for k, v in ok.items() if k != "householdId"},
                    {**ok, "description": "   "}, {**ok, "startDate": "01/01/2027"}]:
            self.assertInvalid("VehicleRegisterRequest", bad)
        self.assertValid("VehicleUpdateRequest", {"plateNumber": "59A1-123.45"})
        self.assertInvalid("VehicleUpdateRequest", {})
        self.assertValid("VehicleDeregisterRequest", {"endDate": "2027-02-01"})
        self.assertInvalid("VehicleDeregisterRequest", {})

    def test_vehicle_responses(self):
        registration = {"id": ID2, "householdId": ID3, "startDate": "2027-01-01", "status": "ACTIVE"}
        vehicle = {"id": ID, "plateNumber": "59A112345", "vehicleType": "CAR", "status": "ACTIVE",
                   "registration": registration, "createdAt": TS, "updatedAt": TS}
        self.assertValid("VehicleResponse", vehicle)
        self.assertValid("VehicleDetailResponse", {**vehicle, "registrations": [registration]})
        self.assertInvalid("VehicleResponse", {**vehicle, "plateNumber": "59a1 12345"})
        self.assertValid("VehicleListResponse", {"items": [vehicle], "page": 0, "size": 20, "totalElements": 1, "totalPages": 1})

    def test_rate_requests(self):
        ok = {"feeCode": "CAR_PARKING", "rateVndPerVehicle": 1, "effectiveFrom": "2027-01-01"}
        self.assertValid("VehicleFeeRateCreateRequest", ok)
        self.assertValid("VehicleFeeRateCreateRequest", {**ok, "effectiveTo": "2027-07-01"})
        for bad in [{**ok, "feeCode": "SERVICE_FEE"}, {**ok, "rateVndPerVehicle": 0},
                    {**ok, "effectiveFrom": "2027-01-15"}, {**ok, "rateVndPerVehicle": 70000.5}]:
            self.assertInvalid("VehicleFeeRateCreateRequest", bad)

    def test_parking_payloads(self):
        self.assertValid("ParkingChargeConfirmRequest", {"month": "2027-02-01"})
        self.assertInvalid("ParkingChargeConfirmRequest", {"month": "2027-02-02"})
        charge = {"id": ID, "billingCycleId": ID2, "billingMonth": "2027-02-01", "dueDate": "2027-02-15",
                  "vehicleRegistrationId": ID3, "plateNumber": "59A112345", "householdId": ID, "apartmentId": ID2,
                  "apartmentCode": "A-0101", "ownerPersonId": ID3, "vehicleFeeRateId": ID, "feeCode": "MOTORCYCLE_PARKING",
                  "rateVndPerVehicle": 70000, "amountDue": 70000, "lifecycleStatus": "ACTIVE", "paymentStatus": "UNPAID",
                  "paidAmount": 0, "outstandingAmount": 70000, "createdAt": TS}
        self.assertValid("ParkingChargeResponse", charge)
        self.assertInvalid("ParkingChargeResponse", {**charge, "feeCode": "SERVICE_FEE"})
        self.assertValid("ParkingChargeBatchResponse", {"billingCycleId": ID, "billingMonth": "2027-02-01",
                                                        "dueDate": "2027-02-15", "chargeCount": 1, "totalAmountDue": 70000})
        preview = {"month": "2027-02-01", "rates": [{"feeCode": "MOTORCYCLE_PARKING", "vehicleFeeRateId": ID, "rateVndPerVehicle": 70000}],
                   "totals": [{"feeCode": "MOTORCYCLE_PARKING", "vehicleCount": 1, "totalAmount": 70000}],
                   "items": [], "warnings": [{"code": "APARTMENT_WITHOUT_OWNER", "vehicleRegistrationId": ID2, "plateNumber": "59A112345"}]}
        self.assertValid("ParkingChargePreviewResponse", preview)
        self.assertInvalid("ParkingChargePreviewResponse", {**preview, "warnings": [{"code": "OTHER", "vehicleRegistrationId": ID2, "plateNumber": "59A112345"}]})

    def test_utility_notice_requests(self):
        ok = {"apartmentId": ID, "utilityType": "ELECTRICITY", "serviceMonth": "2027-01-01", "provider": "EVN",
              "amountVnd": 1250000, "dueDate": "2027-02-10"}
        self.assertValid("UtilityNoticeCreateRequest", ok)
        self.assertValid("UtilityNoticeCreateRequest", {**ok, "readingFrom": 100.5, "readingTo": 180, "providerReference": "N-1",
                                                       "replacesNoticeId": ID2})
        for bad in [{**ok, "utilityType": "GAS"}, {**ok, "amountVnd": 0}, {**ok, "serviceMonth": "2027-01-02"},
                    {**ok, "provider": "  "}, {k: v for k, v in ok.items() if k != "dueDate"}, {**ok, "x": 1}]:
            self.assertInvalid("UtilityNoticeCreateRequest", bad)

    def test_utility_responses(self):
        notice = {"id": ID, "apartmentId": ID2, "apartmentCode": "A-0101", "utilityType": "WATER", "serviceMonth": "2027-01-01",
                  "provider": "Cấp nước", "amountVnd": 90000, "dueDate": "2027-02-10", "lifecycleStatus": "ACTIVE",
                  "chargeId": ID3, "createdAt": TS}
        self.assertValid("UtilityNoticeResponse", notice)
        charge = {"id": ID3, "utilityNoticeId": ID, "apartmentId": ID2, "apartmentCode": "A-0101", "ownerPersonId": ID,
                  "utilityType": "WATER", "serviceMonth": "2027-01-01", "provider": "Cấp nước", "dueDate": "2027-02-10",
                  "amountDue": 90000, "lifecycleStatus": "ACTIVE", "paymentStatus": "UNPAID", "paidAmount": 0,
                  "outstandingAmount": 90000, "createdAt": TS}
        self.assertValid("UtilityChargeResponse", charge)

    def test_allocation_lines_name_exactly_one_charge(self):
        base = {"amount": 1000}
        for key in ("mandatoryChargeId", "parkingChargeId", "utilityChargeId"):
            self.assertValid("PaymentAllocationRequest", {**base, key: ID})
        self.assertInvalid("PaymentAllocationRequest", base)
        self.assertInvalid("PaymentAllocationRequest", {**base, "mandatoryChargeId": ID, "parkingChargeId": ID2})
        self.assertInvalid("PaymentAllocationRequest", {"mandatoryChargeId": ID})

    def test_allocation_response_carries_family(self):
        line = {"id": ID, "chargeFamily": "PARKING", "chargeCode": "CAR_PARKING", "parkingChargeId": ID2,
                "apartmentId": ID3, "apartmentCode": "A-0101", "billingMonth": "2027-01-01", "amount": 1000}
        self.assertValid("PaymentAllocationResponse", line)
        self.assertInvalid("PaymentAllocationResponse", {**line, "chargeFamily": "OTHER"})

    def test_statistics_responses(self):
        totals = {"amountDue": 140000, "netCollected": 70000, "outstanding": 70000, "collectionRate": 0.5}
        self.assertValid("ParkingFeeStatisticsResponse", {"items": [
            {"billingMonth": "2027-01-01", "feeCode": "MOTORCYCLE_PARKING", "chargeCount": 2, "amountDue": 140000,
             "netCollected": 70000, "outstanding": 70000, "collectionRate": 0.5}], "totals": totals})
        self.assertValid("UtilityChargeStatisticsResponse", {"items": [
            {"serviceMonth": "2027-01-01", "utilityType": "INTERNET", "chargeCount": 1, "amountDue": 300000,
             "netCollected": 0, "outstanding": 300000, "collectionRate": None}], "totals": {**totals, "collectionRate": None}})

    def test_resident_portal_exposes_informational_parking_and_utility_rows(self):
        schema = self.spec["components"]["schemas"]["ResidentPortalResponse"]
        self.assertIn("parkingCharges", schema["required"])
        self.assertIn("utilityCharges", schema["required"])
        payload = {"householdId": ID, "representativeName": "An", "members": [], "mandatoryFees": [], "contributions": [],
                   "parkingCharges": [{"billingMonth": "2027-01", "dueDate": "2027-01-15", "plateNumber": "59A112345",
                                       "feeCode": "CAR_PARKING", "amountDue": 1, "amountCollected": 0, "outstanding": 1,
                                       "settlementStatus": "UNPAID"}],
                   "utilityCharges": [{"serviceMonth": "2027-01", "dueDate": "2027-02-10", "utilityType": "WATER",
                                       "provider": "X", "amountDue": 1, "amountCollected": 0, "outstanding": 1,
                                       "settlementStatus": "UNPAID"}]}
        self.assertValid("ResidentPortalResponse", payload)
        self.assertInvalid("ResidentPortalResponse", {k: v for k, v in payload.items() if k != "utilityCharges"})

    def test_every_new_path_is_a_documented_resource_path(self):
        pattern = re.compile(r"^/api/v1/[a-z]+(-[a-z]+)*(/\{id\}(/[a-z]+)?|/preview|/[a-z]+(-[a-z]+)*)?$")
        for path, _ in OPERATIONS:
            self.assertRegex(path, pattern)


if __name__ == "__main__":
    unittest.main()

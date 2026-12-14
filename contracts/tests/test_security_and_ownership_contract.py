"""Every protected operation declares bearerAuth; the first-owner operation is well formed."""

from pathlib import Path
import unittest

import yaml

CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"
PUBLIC = {
    "getHealth", "login", "refreshToken", "activateAccount", "requestPasswordReset", "resetPassword",
    "activateResidentAccount", "loginResident", "refreshResidentToken",
}
METHODS = {"get", "post", "put", "patch", "delete"}


class SecurityAndOwnershipContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))

    def operations(self):
        for path, item in self.spec["paths"].items():
            for method, operation in item.items():
                if method in METHODS:
                    yield path, method, operation

    def test_only_the_documented_public_operations_are_unauthenticated(self):
        open_operations = {
            operation["operationId"]
            for _, _, operation in self.operations()
            if operation.get("security") == []
        }
        self.assertEqual(PUBLIC, open_operations)

    def test_every_other_operation_requires_the_bearer_token(self):
        for path, method, operation in self.operations():
            if operation["operationId"] in PUBLIC:
                continue
            security = operation.get("security", self.spec.get("security"))
            self.assertEqual([{"bearerAuth": []}], security, f"{method.upper()} {path}")

    def test_initial_owner_operation_is_post_only_and_strict(self):
        path = self.spec["paths"]["/api/v1/apartments/{id}/initial-owner"]
        self.assertEqual({"parameters", "post"}, set(path))
        operation = path["post"]
        self.assertEqual("assignInitialApartmentOwner", operation["operationId"])
        self.assertEqual({"201", "400", "404", "409", "422"}, set(operation["responses"]))
        schema = self.spec["components"]["schemas"]["ApartmentInitialOwnerRequest"]
        self.assertEqual(["ownerId", "startDate"], schema["required"])

    def test_authority_exports_are_get_only_csv_downloads(self):
        expected = {
            "/api/v1/households/export": "exportResidents",
            "/api/v1/temporary-absences/export": "exportTemporaryAbsences",
            "/api/v1/temporary-residences/export": "exportTemporaryResidences",
        }
        for path, operation_id in expected.items():
            item = self.spec["paths"][path]
            self.assertEqual({"get"}, set(item), path)
            operation = item["get"]
            self.assertEqual(operation_id, operation["operationId"])
            self.assertEqual([{"bearerAuth": []}], operation["security"])
            self.assertIn("text/csv", operation["responses"]["200"]["content"])
            self.assertIn("422", operation["responses"])

    def test_resident_authentication_and_portal_are_separate_from_staff(self):
        public = {
            ("/api/v1/resident/accounts/{id}/activate", "post", "activateResidentAccount"),
            ("/api/v1/resident/auth", "post", "loginResident"),
            ("/api/v1/resident/auth/refresh", "post", "refreshResidentToken"),
        }
        for path, method, operation_id in public:
            operation = self.spec["paths"][path][method]
            self.assertEqual(operation_id, operation["operationId"])
            self.assertEqual([], operation["security"])

        for path, method in [
            ("/api/v1/resident/auth/logout", "post"),
            ("/api/v1/resident/portal", "get"),
            ("/api/v1/households/{householdId}/resident-account", "get"),
            ("/api/v1/households/{householdId}/resident-account/invitation", "post"),
        ]:
            operation = self.spec["paths"][path][method]
            self.assertEqual([{"bearerAuth": []}], operation["security"])


if __name__ == "__main__":
    unittest.main()

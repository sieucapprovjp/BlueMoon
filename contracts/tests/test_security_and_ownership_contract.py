"""Every protected operation declares bearerAuth; the first-owner operation is well formed."""

from pathlib import Path
import unittest

import yaml

CONTRACT = Path(__file__).resolve().parents[1] / "openapi.yaml"
PUBLIC = {
    "getHealth", "login", "refreshToken", "activateAccount", "requestPasswordReset", "resetPassword",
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


if __name__ == "__main__":
    unittest.main()

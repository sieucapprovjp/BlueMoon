"""Validate the A2 authentication contract and payload schemas."""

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


class AuthContractTest(unittest.TestCase):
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

    def operation(self, path, method):
        return self.spec["paths"][path][method]

    def test_complete_openapi_document(self):
        validate(self.spec)

    def test_operations_methods_and_security(self):
        expected = [
            ("/api/v1/accounts", "get", "listAccounts"),
            ("/api/v1/accounts", "post", "issueStaffAccount"),
            (
                "/api/v1/accounts/{id}/send-replacement-activation-link",
                "post",
                "sendReplacementActivationLink",
            ),
            ("/api/v1/accounts/{id}/activate", "post", "activateAccount"),
            ("/api/v1/accounts/{id}/disable", "post", "disableStaffAccount"),
            ("/api/v1/accounts/{id}/restore", "post", "restoreStaffAccount"),
            ("/api/v1/auth", "post", "login"),
            ("/api/v1/auth/refresh", "post", "refreshToken"),
            ("/api/v1/auth/logout", "post", "logout"),
            ("/api/v1/me", "get", "getCurrentAccount"),
            ("/api/v1/me", "put", "updateMyProfile"),
            ("/api/v1/auth/change-password", "put", "changeMyPassword"),
            ("/api/v1/auth/request-reset", "post", "requestPasswordReset"),
            ("/api/v1/auth/reset", "post", "resetPassword"),
        ]
        for path, method, operation_id in expected:
            operation = self.operation(path, method)
            with self.subTest(operation=operation_id):
                self.assertEqual(operation_id, operation["operationId"])

        public = {
            "activateAccount",
            "login",
            "refreshToken",
            "requestPasswordReset",
            "resetPassword",
        }
        for path, method, operation_id in expected:
            operation = self.operation(path, method)
            with self.subTest(operation=operation_id, security="public"):
                if operation_id in public:
                    self.assertEqual([], operation["security"])
                else:
                    self.assertEqual([{"bearerAuth": []}], operation["security"])

    def test_every_nonpublic_operation_requires_a_bearer_token(self):
        public = {
            ("/health", "get"),
            ("/api/v1/accounts/{id}/activate", "post"),
            ("/api/v1/auth", "post"),
            ("/api/v1/auth/refresh", "post"),
            ("/api/v1/auth/request-reset", "post"),
            ("/api/v1/auth/reset", "post"),
        }
        http_methods = {"get", "post", "put", "patch", "delete", "head", "options"}
        for path, path_item in self.spec["paths"].items():
            for method, operation in path_item.items():
                if method not in http_methods:
                    continue
                with self.subTest(path=path, method=method):
                    if (path, method) in public:
                        self.assertEqual([], operation.get("security"))
                    else:
                        self.assertEqual([{"bearerAuth": []}], operation.get("security"))
                    self.assertNotIn("x-target-security", operation)

    def test_error_responses_for_state_changes(self):
        for path, method, operation_id in [
            ("/api/v1/accounts", "post", "issueStaffAccount"),
            (
                "/api/v1/accounts/{id}/send-replacement-activation-link",
                "post",
                "sendReplacementActivationLink",
            ),
            ("/api/v1/accounts/{id}/activate", "post", "activateAccount"),
            ("/api/v1/accounts/{id}/disable", "post", "disableStaffAccount"),
            ("/api/v1/accounts/{id}/restore", "post", "restoreStaffAccount"),
        ]:
            operation = self.operation(path, method)
            with self.subTest(operation=operation_id):
                self.assertIn("409", operation["responses"])

        for path, method in [
            ("/api/v1/accounts", "get"),
            ("/api/v1/accounts", "post"),
            ("/api/v1/auth/logout", "post"),
            ("/api/v1/me", "get"),
            ("/api/v1/me", "put"),
            ("/api/v1/auth/change-password", "put"),
        ]:
            operation = self.operation(path, method)
            with self.subTest(operation=operation["operationId"]):
                self.assertIn("401", operation["responses"])

        # Role-gated administrator operations document 403; self-service
        # operations are available to every authenticated account.
        for path, method in [
            ("/api/v1/accounts", "get"),
            ("/api/v1/accounts", "post"),
            ("/api/v1/accounts/{id}/send-replacement-activation-link", "post"),
            ("/api/v1/accounts/{id}/disable", "post"),
            ("/api/v1/accounts/{id}/restore", "post"),
        ]:
            operation = self.operation(path, method)
            with self.subTest(operation=operation["operationId"], status=403):
                self.assertIn("403", operation["responses"])

    def test_login_and_refresh_return_a_rotating_token_pair(self):
        for schema in ["LoginResponse", "RefreshResponse"]:
            payload = {
                "accessToken": "access",
                "refreshToken": "refresh",
                "accessTokenExpiresAt": "2026-12-12T00:30:00Z",
                "refreshTokenExpiresAt": "2027-01-11T00:00:00Z",
            }
            self.assertFalse(self.errors(schema, payload))
            for field in payload:
                missing = {k: v for k, v in payload.items() if k != field}
                self.assertTrue(self.errors(schema, missing))

    def test_staff_account_issue_cannot_escalate_privileges(self):
        valid = {"email": "staff@example.com", "fullName": "Nguyễn Văn An"}
        self.assertFalse(self.errors("StaffAccountRequest", valid))
        for payload in [
            {},
            {"email": "not-an-email", "fullName": "Nguyễn Văn An"},
            {**valid, "role": "ACCOUNT_ADMIN"},
            {**valid, "status": "ACTIVE"},
        ]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("StaffAccountRequest", payload))

    def test_activation_requires_token_and_policy_password(self):
        valid = {"token": "activation-token", "newPassword": "Abcdefg1"}
        self.assertFalse(self.errors("ActivateAccountRequest", valid))
        for payload in [{}, {"token": "activation-token"}, {**valid, "accountId": "x"}]:
            with self.subTest(payload=payload):
                self.assertTrue(self.errors("ActivateAccountRequest", payload))

    def test_account_status_and_role_enums(self):
        base = {
            "id": "019ac400-0000-7000-8000-000000000001",
            "email": "staff@example.com",
            "fullName": "Nguyễn Văn An",
            "createdAt": "2026-12-12T00:00:00Z",
            "updatedAt": "2026-12-12T00:00:00Z",
        }
        for role in ["ACCOUNT_ADMIN", "STAFF"]:
            for status in ["PENDING_ACTIVATION", "ACTIVE", "DISABLED"]:
                payload = {**base, "role": role, "status": status}
                with self.subTest(role=role, status=status):
                    self.assertFalse(self.errors("AccountResponse", payload))
        for role, status in [("ADMIN", "ACTIVE"), ("STAFF", "LOCKED"), (None, "ACTIVE")]:
            with self.subTest(role=role, status=status):
                self.assertTrue(
                    self.errors("AccountResponse", {**base, "role": role, "status": status})
                )


    def test_issue_and_replacement_report_the_email_send_outcome(self):
        account = {
            "id": "019ac400-0000-7000-8000-0000000000a1",
            "email": "staff@example.com",
            "fullName": "Staff One",
            "role": "STAFF",
            "status": "PENDING_ACTIVATION",
            "createdAt": "2026-12-13T00:00:00Z",
            "updatedAt": "2026-12-13T00:00:00Z",
        }
        for sent in (True, False):
            with self.subTest(sent=sent):
                self.assertEqual(
                    [], self.errors("StaffAccountResponse", {**account, "activationEmailSent": sent})
                )
        self.assertTrue(self.errors("StaffAccountResponse", account))
        self.assertTrue(
            self.errors("StaffAccountResponse", {**account, "activationEmailSent": True, "x": 1})
        )
        for path, status in [
            ("/api/v1/accounts", "201"),
            ("/api/v1/accounts/{id}/send-replacement-activation-link", "200"),
        ]:
            operation = self.operation(path, "post")
            with self.subTest(path=path):
                ref = operation["responses"][status]["content"]["application/json"]["schema"]["$ref"]
                self.assertTrue(ref.endswith("/StaffAccountResponse"))


if __name__ == "__main__":
    unittest.main()

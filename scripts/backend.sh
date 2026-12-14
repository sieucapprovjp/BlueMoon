#!/usr/bin/env bash
set -euo pipefail

task="${1:-run}"
case "$task" in run|test|verify) ;; *) echo 'Usage: bash scripts/backend.sh [run|test|verify]' >&2; exit 2 ;; esac
repository_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"

if [[ -f "$repository_root/.env" ]]; then
  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    [[ "$line" =~ ^[[:space:]]*$ || "$line" =~ ^[[:space:]]*# ]] && continue
    if [[ ! "$line" =~ ^([A-Z][A-Z0-9_]*)=(.*)$ ]]; then
      echo 'Invalid .env line. Use literal KEY=value lines without export, interpolation, or multiline values.' >&2
      exit 1
    fi
    key="${BASH_REMATCH[1]}"
    value="${BASH_REMATCH[2]}"
    case "$key" in
      SPRING_PROFILES_ACTIVE|SERVER_PORT|FRONTEND_ORIGIN|SPRING_DATASOURCE_URL|SPRING_DATASOURCE_USERNAME|SPRING_DATASOURCE_PASSWORD|APP_INITIAL_ADMIN_ENABLED|APP_INITIAL_ADMIN_EMAIL|APP_INITIAL_ADMIN_FULL_NAME|APP_FEE_DEFAULT_RATES_ENABLED|APP_FEE_SERVICE_RATE|APP_FEE_MANAGEMENT_RATE|APP_FEE_RATES_EFFECTIVE_FROM|APP_AUTH_JWT_SECRET|APP_MAIL_HOST|APP_MAIL_PORT|APP_MAIL_USERNAME|APP_MAIL_PASSWORD|APP_MAIL_FROM|APP_MAIL_STARTTLS)
        # Preserve explicit process settings and never evaluate file contents.
        if ! printenv "$key" >/dev/null; then export "$key=$value"; fi
        ;;
    esac
  done < "$repository_root/.env"
fi

if [[ "$task" != test ]]; then
  for key in SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD FRONTEND_ORIGIN; do
    if [[ -z "${!key:-}" ]]; then
      echo "Missing $key. Configure .env or process environment variables." >&2
      exit 1
    fi
  done
fi

cd "$repository_root/backend"
[[ "$task" == run ]] && task=spring-boot:run
exec bash ./mvnw "$task"

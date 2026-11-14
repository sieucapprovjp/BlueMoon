# Plan: Person (Cư dân) Feature Slice

> Approved plan for lane C milestone C1 (see [`team_plan.md`](../team_plan.md)). Kept in the repository so every member works from the same document.

## Bối cảnh

- Slice apartment đã hoàn tất và merge vào `main`. Bước tiếp theo theo dependency chain: **person** → household → ownership/occupancy → phí (ADR-007/008).
- Bảng `person` **đã tồn tại** trong `V2__create_apartment_population_schema.sql` → **không cần Flyway migration**, không cần đăng ký V4 trong ledger.
- Yêu cầu gốc: FR-RES-001 / US-RES-001 (Accepted — ADR-007). Scope đã chốt: CRUD + archive/restore + filter tìm kiếm.
- Không có quyết định PRD mở nào chặn slice này (password policy/email chỉ chặn auth).

## Bước 0 — Branch

1. Tạo branch mới `codex/person-slice` từ `main` (branch `codex/apartment-backend-slice` đã merge xong).

## Bước 1 — Contract trước (`contracts/openapi.yaml`)

Thêm tag `People` và paths (clone pattern apartment, mọi operation khai báo `security: []` như apartment):

| Method | Path | operationId | Success | Errors |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/people` | `listPeople` | 200 `PersonListResponse` | 400 (malformed query), 422 (giá trị/sort không hợp lệ) |
| POST | `/api/v1/people` | `createPerson` | 201 `PersonResponse` | 400, 409 (CCCD đã tồn tại), 422 |
| GET | `/api/v1/people/{id}` | `getPerson` | 200 `PersonResponse` | 404 |
| PATCH | `/api/v1/people/{id}` | `updatePerson` | 200 `PersonResponse` | 400, 404, 409, 422 |
| POST | `/api/v1/people/{id}/archive` | `archivePerson` | 200 `PersonResponse` | 404, 409 (đã lưu trữ) |
| POST | `/api/v1/people/{id}/restore` | `restorePerson` | 200 `PersonResponse` | 404, 409 (đang hoạt động) |

Schemas mới (reuse `ResourceId`, `Timestamp`, `PageMetadata`, `Error`, params `Page`/`Size`/`Sort`):

- `PersonRequest`: `fullName` (required, `@NotBlank`, max 255), `gender` (optional, enum `MALE|FEMALE|OTHER`), `phone` (optional, max 32), `email` (optional, max 320, format email), `nationalId` (optional, pattern `^[0-9]{12}$`).
- `PersonResponse`: `id`, `fullName`, `gender`, `phone`, `email`, `nationalId`, `archivedAt` (nullable, omit khi active — mirror `retiredAt` NON_NULL), `createdAt`, `updatedAt`. **Không** expose `searchName` (trường nội bộ).
- `PersonListResponse`: `items[]` + `page` (`PageMetadata`).
- List params: `page`, `size`, `sort` + filters `q` (chứa trong tên, không dấu/không phân biệt hoa thường), `nationalId`, `email`, `phone`, `status` (`ACTIVE|ARCHIVED`). Sort allowlist: `fullName`, `createdAt`, `updatedAt` — mặc định `fullName,asc`, tie-breaker `id` (quy tắc `docs/architecture/api.md`: sort ngoài allowlist → 422).

## Bước 2 — Backend (`backend/`, package `vn.bluemoon.person`)

Mirror đúng cấu trúc `vn.bluemoon.apartment`:

1. **Tách `PageMetadata` dùng chung**: chuyển `vn.bluemoon.apartment.dto.PageMetadata` → `vn.bluemoon.common.dto.PageMetadata` (code kỹ thuật dùng chung, sửa import của `ApartmentListResponse`). Không đổi behavior.
2. `person/entity/Person.java` — map đúng bảng V2 (`jpa ddl-auto: validate`): `id` UUIDv7, `fullName`, `searchName` (NOT NULL — backend tự sinh), `gender`, `phone`, `email`, `nationalId`, `archivedAt`, audit columns. Static `normalizeEmail()` (trim + lowercase), `normalizeNationalId()` (trim, giữ 12 chữ số). `archive()`/`restore()` đặt/xóa `archivedAt = Instant.now()`.
3. `person/service/SearchNameNormalizer.java` — thuật toán theo `database_schema.md` (đúng chữ): **trim → lowercase (Locale.ROOT) → bỏ dấu tiếng Việt (NFD + strip `\p{M}`) → `đ/Đ` → `d` → gộp whitespace**. Ví dụ: `"Nguyễn Văn Ắt"` → `"nguyen van at"`; `"Đặng  Thị"` → `"dang thi"`. Entity gọi trong constructor + setter của `fullName` để `searchName` luôn đồng bộ.
4. `person/repository/PersonRepository.java` — `JpaRepository<Person, UUID> + JpaSpecificationExecutor<Person>`; `boolean existsByNationalId(String)`.
5. `person/service/PersonService.java` — `@Transactional`; uniqueness CCCD khi create và khi update nếu đổi giá trị → `PersonConflictException`; filter qua `Specification` (q: normalize bằng `SearchNameNormalizer` rồi `LIKE %q%` trên `searchName` — tận dụng GIN trigram; `nationalId`/`email`/`phone` exact; `status` ACTIVE = `archivedAt IS NULL`, ARCHIVED = `IS NOT NULL`); **sort allowlist** `{fullName, createdAt, updatedAt}` + mặc định `fullName ASC, id ASC`, giá trị lạ → 422.
6. Exceptions + handler: `PersonNotFoundException`, `PersonConflictException` trong `person/service`; thêm 2 `@ExceptionHandler` tương ứng vào `common/exception/ApiExceptionHandler.java` (404 `RESOURCE_NOT_FOUND`, 409 `DATA_CONFLICT` — copy pattern apartment).
7. `person/controller/PersonController.java` — `/api/v1/people`, `@Tag(name = "People")`, `@PageableDefault(size = 20)`, POST trả 201, annotation `@Operation`/`@Schema` đầy đủ như apartment.
8. `person/dto/` — `PersonRequest` (Bean Validation như contract), `PersonResponse` (record + `static from(Person)`, `@JsonInclude(NON_NULL)`), `PersonListResponse` (dùng `common.dto.PageMetadata`), `PersonFilter`.
9. `config/SecurityConfig.java` — thêm `auth.requestMatchers("/api/v1/people/**").permitAll();` trước `anyRequest().denyAll()` (kèm comment cùng style apartment: mở cửa đến khi milestone authentication).
10. Tests (mirror apartment):
    - `person/controller/PersonControllerTest.java` — `@WebMvcTest(PersonController.class)` + `@Import({SecurityConfig, RequestIdFilter, ApiExceptionHandler})`: 201 + normalized email; 409 CCCD trùng; 422 tên rỗng/CCCD sai 12 số/gender lạ/email sai/sort ngoài allowlist; 404; ArgumentCaptor kiểm tra filter truyền đúng.
    - `person/SearchNameNormalizerTest.java` (unit thuần) — case tiếng Việt: dấu đầy đủ (ạ ế ỉ ỗ ự), `đ→d`, hoa/thường, nhiều khoảng trắng, chuỗi có sẵn không dấu.
    - `person/PersonIT.java` — `@SpringBootTest(RANDOM_PORT)` + `@ActiveProfiles("local")`: CCCD test sinh từ prefix 6 số theo run (VD `RUN6` từ timestamp) + 6 số duy nhất, `@AfterEach` xóa `WHERE national_id LIKE 'RUN6%'`; assert đủ 6 endpoints + **tìm kiếm không dấu** (tạo `"Nguyễn Văn Ắt"`, `q=nguyen van a` tìm thấy) + `archivedAt` biến mất trong JSON khi active.

## Bước 3 — Frontend (`frontend/src/features/person`)

Mirror đúng `features/apartment`:

1. **Tách type dùng chung**: chuyển `PageMetadata` từ `features/apartment/types/apartment.ts` → `src/lib/api/types.ts` (reusable technical code — được phép), sửa import apartment.
2. `types/person.ts` — `Person`, `PersonRequest`, `PersonGender`, `PersonStatusFilter`, `PersonListResponse`, `PersonListQuery` (mirror contract).
3. `api/people.ts` — `BASE_PATH = '/api/v1/people'`, 6 hàm typed; `toQueryParams()` gửi luôn `page/size/sort` (mặc định `'fullName,asc'`), chỉ gửi filter có giá trị.
4. `queries/personQueries.ts` — `personKeys = { all: ['person'], lists(), list(query), detail(id) }`; 6 hooks; mọi mutation `invalidateQueries({ queryKey: personKeys.all })`; toast do component tự bắn (không nằm trong hook).
5. `validation.ts` — message tiếng Việt: "Vui lòng nhập họ tên.", "Họ tên tối đa 255 ký tự.", "Số CCCD phải gồm đúng 12 chữ số.", "Email không hợp lệ.", "Số điện thoại tối đa 32 ký tự." + `toPersonRequest()`.
6. `filters.ts` — `PersonFilters { q, nationalId, email, phone, status }`, `hasActiveFilters`, `validateFilters`, `toListQuery`.
7. Components: `PersonTable` (cột: họ tên, CCCD, giới tính, điện thoại, email, trạng thái Chip, hành động), `PersonForm` (TextField họ tên/CCCD/phone/email + Select giới tính; merge clientErrors + server fieldErrors; 409 CCCD trùng → thông báo trên trường nationalId), `PersonFiltersForm` (SearchField tên + TextField CCCD/email/phone + Select trạng thái), `PersonStatusDialog` (COPY record cho archive/restore — "Lưu trữ"/"Khôi phục", chip "Đang hoạt động"/"Đã lưu trữ", toast "Đã lưu trữ cư dân {name}.").
8. Pages: `PersonListPage` (draft/applied filters, phân trang Prev/Next theo `page.totalPages`), `PersonFormPage` (`useParams` id → create/update).
9. Routes: `features/person/routes.tsx` (`people`, `people/new`, `people/:id/edit`); append `...personRoutes` trong `src/app/router/routes.tsx`; thêm `NavLink` "Cư dân" → `/people` trong `src/layouts/ShellLayout.tsx` (giữ `/` redirect → `/apartments`).
10. Tests mirror apartment (`vi.mock('../api/people')`, `renderRoute`, factory helpers): api test, validation test, filters test, form test (validate + map 409/422), dialog test (invalidate `['person']`), list page test — mục tiêu ~30–40 test.

## Bước 4 — Docs

- `docs/project/tasks.md`: chuyển task person slice sang Done khi xong (kèm số liệu test).
- `docs/architecture/frontend.md`: cập nhật 1 dòng status (person slice là feature mới nhất; `PageMetadata` type chuyển vào `src/lib/api/types.ts`).
- Không đổi PRD (FR-RES-001 đã Accepted), không đổi `database_schema.md` (không có schema change).

## Files chính

| Vùng | File |
| --- | --- |
| Contract | `contracts/openapi.yaml` |
| Backend mới | `backend/src/main/java/vn/bluemoon/person/**` (entity, repository, service, controller, dto, `SearchNameNormalizer`) |
| Backend sửa | `common/dto/PageMetadata.java` (mới, dời từ apartment), `common/exception/ApiExceptionHandler.java`, `config/SecurityConfig.java`, `apartment/dto/ApartmentListResponse.java` (import) |
| Backend tests | `backend/src/test/java/vn/bluemoon/person/**` (ControllerTest, SearchNameNormalizerTest, PersonIT) |
| Frontend mới | `frontend/src/features/person/**` |
| Frontend sửa | `src/lib/api/types.ts` (mới), `features/apartment/types/apartment.ts` (export lại/đổi import), `src/app/router/routes.tsx`, `src/layouts/ShellLayout.tsx` |
| Docs | `docs/project/tasks.md`, `docs/architecture/frontend.md` |

## Verification

1. **Backend**: `docker compose up -d --wait` (PostgreSQL 18) → `cd backend && ./mvnw verify` — pass gồm: test cũ không vỡ, `PersonControllerTest`, `SearchNameNormalizerTest`, `PersonIT` (cả case tìm kiếm không dấu). Hibernate `validate` sẽ bắt ngay nếu entity mapping lệch bảng V2.
2. **Frontend**: `cd frontend && npm run lint && npm run format:check && npm run typecheck && npm run test && npm run build` — tất cả xanh.
3. **Thủ công (flow thật)**: chạy backend (`scripts/backend.ps1 run`) + frontend → tạo cư dân "Nguyễn Văn Ắt" → tìm "nguyen van a" thấy kết quả → tạo trùng CCCD nhận 409 hiện trên trường → sửa → Lưu trữ/Khôi phục qua dialog → kiểm tra Swagger UI khớp contract.
4. **Commit** theo conventional commits (`feat(person): …`, `test: …`), PR 1 reviewer + CI trước khi merge.

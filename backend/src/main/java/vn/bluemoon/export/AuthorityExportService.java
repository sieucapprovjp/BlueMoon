package vn.bluemoon.export;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.common.security.CurrentActor;

/**
 * FR-RES-007 / ADR-013: CSV handoff files for competent authorities. Every export is capped, never silently
 * truncated, and leaves an audit line in the application log with the actor and row count.
 */
@Service
public class AuthorityExportService {
  public static final int MAX_ROWS = 20_000;
  private static final Logger LOG = LoggerFactory.getLogger(AuthorityExportService.class);
  private static final ZoneId BUILDING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final Set<String> STATUSES = Set.of("REGISTERED", "ENDED", "CANCELLED");

  static final List<String> RESIDENT_HEADER = List.of("Loại cư trú", "Họ và tên", "Giới tính", "CCCD",
      "Số điện thoại", "Căn hộ", "Mã hộ", "Chủ hộ", "Hiện trạng", "Từ ngày", "Đến ngày (dự kiến)");
  static final List<String> RECORD_HEADER = List.of("Mã bản ghi", "Họ và tên", "Giới tính", "CCCD",
      "Số điện thoại", "Mã hộ", "Căn hộ", "Từ ngày", "Đến ngày (dự kiến)", "Đến ngày (thực tế)",
      "Trạng thái", "Nơi đến / nơi ở trước", "Lý do", "Thời điểm hủy");
  private static final Map<String, String> RESIDENCY = Map.of(
      "PERMANENT", "Thường trú", "TEMPORARY_RESIDENT", "Tạm trú");
  private static final Map<String, String> PRESENCE = Map.of(
      "PRESENT", "Có mặt", "TEMPORARILY_ABSENT", "Tạm vắng");
  private static final Map<String, String> STATUS = Map.of(
      "REGISTERED", "Đang hiệu lực", "ENDED", "Đã kết thúc", "CANCELLED", "Đã hủy");
  private static final Map<String, String> GENDER = Map.of("MALE", "Nam", "FEMALE", "Nữ", "OTHER", "Khác");

  private final AuthorityExportRepository repository;

  public AuthorityExportService(AuthorityExportRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public byte[] residents(LocalDate asOf) {
    LocalDate date = asOf != null ? asOf : LocalDate.now(BUILDING_ZONE);
    List<List<String>> rows = capped(repository.residents(date, MAX_ROWS + 1));
    CsvWriter csv = new CsvWriter().row(RESIDENT_HEADER);
    for (List<String> r : rows) {
      csv.row(List.of(label(RESIDENCY, r.get(0)), r.get(1), label(GENDER, r.get(2)), r.get(3), r.get(4),
          r.get(5), r.get(6), "true".equals(r.get(7)) ? "Có" : "Không", label(PRESENCE, r.get(8)),
          r.get(9), r.get(10)));
    }
    audit("residents", rows.size());
    return csv.toBytes();
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public byte[] temporaryRecords(boolean residence, UUID personId, UUID householdId, String status,
      LocalDate dateFrom, LocalDate dateTo) {
    if (status != null && !STATUSES.contains(status)) {
      throw ExportException.invalid("status", "Status must be REGISTERED, ENDED or CANCELLED.");
    }
    if (dateFrom != null && dateTo != null && !dateFrom.isBefore(dateTo)) {
      throw ExportException.invalid("dateTo", "dateFrom must be before dateTo.");
    }
    List<List<String>> rows = capped(repository.temporaryRecords(
        residence, personId, householdId, status, dateFrom, dateTo, MAX_ROWS + 1));
    CsvWriter csv = new CsvWriter().row(RECORD_HEADER);
    for (List<String> r : rows) {
      csv.row(List.of(r.get(0), r.get(1), label(GENDER, r.get(2)), r.get(3), r.get(4), r.get(5), r.get(6),
          r.get(7), r.get(8), r.get(9), label(STATUS, r.get(10)), r.get(11), r.get(12), r.get(13)));
    }
    audit(residence ? "temporary-residences" : "temporary-absences", rows.size());
    return csv.toBytes();
  }

  private static List<List<String>> capped(List<List<String>> rows) {
    if (rows.size() > MAX_ROWS) throw ExportException.tooLarge(MAX_ROWS);
    return rows;
  }

  private static String label(Map<String, String> labels, String code) {
    return labels.getOrDefault(code, code);
  }

  private static void audit(String dataset, int rows) {
    LOG.info("Authority export dataset={} rows={} actor={}", dataset, rows, CurrentActor.accountIdOrNull());
  }
}

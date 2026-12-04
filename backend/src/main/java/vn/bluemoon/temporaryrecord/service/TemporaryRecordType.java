package vn.bluemoon.temporaryrecord.service;

/** SQL identifiers are fixed here and never taken from client input. */
public enum TemporaryRecordType {
  ABSENCE("temporary_absence", "destination"),
  RESIDENCE("temporary_residence", "previous_location");

  private final String table;
  private final String locationColumn;

  TemporaryRecordType(String table, String locationColumn) {
    this.table = table;
    this.locationColumn = locationColumn;
  }

  public String table() { return table; }
  public String locationColumn() { return locationColumn; }
}

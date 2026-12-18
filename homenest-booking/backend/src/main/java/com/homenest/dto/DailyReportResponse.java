package com.homenest.dto;

public class DailyReportResponse {
  private final String date;
  private final int occupiedRooms;
  private final int totalRooms;
  private final int occupancyRate;
  private final int roomRevenue;
  private final int cancellationPenalty;

  public DailyReportResponse(
      String date,
      int occupiedRooms,
      int totalRooms,
      int occupancyRate,
      int roomRevenue,
      int cancellationPenalty) {
    this.date = date;
    this.occupiedRooms = occupiedRooms;
    this.totalRooms = totalRooms;
    this.occupancyRate = occupancyRate;
    this.roomRevenue = roomRevenue;
    this.cancellationPenalty = cancellationPenalty;
  }

  public String getDate() { return date; }
  public int getOccupiedRooms() { return occupiedRooms; }
  public int getTotalRooms() { return totalRooms; }
  public int getOccupancyRate() { return occupancyRate; }
  public int getRoomRevenue() { return roomRevenue; }
  public int getCancellationPenalty() { return cancellationPenalty; }
}

/** An immutable row of the EV registration CSV data set. */
public final class EVRecord {
    private final String date;
    private final String county;
    private final String state;
    private final String primaryUse;
    private final long batteryElectricVehicles;
    private final long plugInHybridElectricVehicles;
    private final long electricVehicleTotal;
    private final long nonElectricVehicleTotal;
    private final long totalVehicles;
    private final double percentEV;

    public EVRecord(String date, String county, String state, String primaryUse,
                    long batteryElectricVehicles, long plugInHybridElectricVehicles,
                    long electricVehicleTotal, long nonElectricVehicleTotal,
                    long totalVehicles, double percentEV) {
        this.date = date;
        this.county = county;
        this.state = state;
        this.primaryUse = primaryUse;
        this.batteryElectricVehicles = batteryElectricVehicles;
        this.plugInHybridElectricVehicles = plugInHybridElectricVehicles;
        this.electricVehicleTotal = electricVehicleTotal;
        this.nonElectricVehicleTotal = nonElectricVehicleTotal;
        this.totalVehicles = totalVehicles;
        this.percentEV = percentEV;
    }

    public String getDate() { return date; }
    public String getCounty() { return county; }
    public String getState() { return state; }
    public String getPrimaryUse() { return primaryUse; }
    public long getBatteryElectricVehicles() { return batteryElectricVehicles; }
    public long getPlugInHybridElectricVehicles() { return plugInHybridElectricVehicles; }
    public long getElectricVehicleTotal() { return electricVehicleTotal; }
    public long getNonElectricVehicleTotal() { return nonElectricVehicleTotal; }
    public long getTotalVehicles() { return totalVehicles; }
    public double getPercentEV() { return percentEV; }

    @Override
    public String toString() {
        return String.format(java.util.Locale.US,
                "%s | %s, %s | %s | BEVs: %,d | PHEVs: %,d | EV: %,d | EV %%: %.2f",
                date, county.isEmpty() ? "Unknown county" : county,
                state.isEmpty() ? "Unknown state" : state,
                primaryUse, batteryElectricVehicles, plugInHybridElectricVehicles,
                electricVehicleTotal, percentEV);
    }
}

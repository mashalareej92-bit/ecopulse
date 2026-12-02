package com.ecopulse.app.network.dto;

/** Contract section 2, StationDto. Returned by GET /stations and nested in UserDto. */
public class StationDto {

    private long id;
    private String name;
    private String city;
    /** Region enum as a string, e.g. "POTOHAR". */
    private String region;
    private double latitude;
    private double longitude;

    public long getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getRegion() { return region; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}

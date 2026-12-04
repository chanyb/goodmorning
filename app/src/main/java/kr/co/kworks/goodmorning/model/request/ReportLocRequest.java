package kr.co.kworks.goodmorning.model.request;

import com.google.gson.annotations.SerializedName;

public class ReportLocRequest {
    public String token; // encapsulation
    @SerializedName("loc_datetime")
    public String locDatetime;
    @SerializedName("loc_lat")
    public String locLat; // encapsulation
    @SerializedName("loc_lon")
    public String locLon; // encapsulation
    @SerializedName("loc_acc")
    public float locAcc;
    @SerializedName("loc_etc")
    public String locEtc;


    public ReportLocRequest() {
        locEtc = "";
    }
}

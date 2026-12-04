package kr.co.kworks.goodmorning.model.network;

import kr.co.kworks.goodmorning.model.request.ReportLocRequest;
import kr.co.kworks.goodmorning.model.request.UnlockRequest;
import kr.co.kworks.goodmorning.model.response.ReportLocResponse;
import kr.co.kworks.goodmorning.model.response.UnlockResponse;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

public interface RequestInterface {

    @GET("/")
    Call<ResponseBody> serviceHealthCheck();

    @POST("/api/unlock.do")
    Call<UnlockResponse> unlock(
        @Body UnlockRequest unlockRequest
    );

    @POST("api/reportLoc.do")
    Call<ReportLocResponse> reportLoc(
        @Body ReportLocRequest reportLocRequest
    );


}

package kr.co.kworks.goodmorning.utils;

public class Column {
    private Column() {
    }

    /* 디바이스 정보 */
    public static final String DEVICE_INFO = "device_info";
    public static final String DEVICE_INFO_COLUMN_TEL = "device_tel_num";
    public static final String DEVICE_INFO_APP_TOKEN = "device_app_token";
    public static final String DEVICE_INFO_COLUMN_FCM_TOKEN = "device_fcm_token";
    public static final String[] DEVICE_INFO_COLUMN_LIST = new String[] {
        DEVICE_INFO_COLUMN_TEL, DEVICE_INFO_COLUMN_FCM_TOKEN
    };

    /* User */
    public static final String USER = "user";
    public static final String USER_IS_LOGIN = "user_is_login";

    /* unlock */
    public static final String UNLOCK = "unlock";
    public static final String UNLOCK_DATETIME = "unlock_datetime";
    public static final String UNLOCK_TYPE = "unlock_type";
    public static final String UNLOCK_SUBMIT = "unlock_submit";
    public static final String UNLOCK_ETC = "unlock_etc";
}

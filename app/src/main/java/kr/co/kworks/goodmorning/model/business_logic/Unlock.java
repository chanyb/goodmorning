package kr.co.kworks.goodmorning.model.business_logic;

import android.content.ContentValues;

import kr.co.kworks.goodmorning.utils.CalendarHandler;
import kr.co.kworks.goodmorning.utils.Column;

public class Unlock {
    public static final int TYPE_UNLOCK = 1;
    public static final int TYPE_CALL = 2;
    public static final int TYPE_ALARM = 3;

    public String datetime;
    public int type;
    public int submit;
    public String etc;

    public Unlock() {
        CalendarHandler calendarHandler = new CalendarHandler();
        datetime = calendarHandler.getCurrentDatetimeString();
        type = TYPE_UNLOCK;
        submit = 0;
    }

    public ContentValues getContentValues() {
        ContentValues cv = new ContentValues();
        cv.put(Column.UNLOCK_DATETIME, datetime);
        cv.put(Column.UNLOCK_TYPE, type);
        cv.put(Column.UNLOCK_SUBMIT, submit);
        cv.put(Column.UNLOCK_ETC, etc);
        return cv;
    }


}

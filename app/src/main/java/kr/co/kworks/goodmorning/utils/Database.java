package kr.co.kworks.goodmorning.utils;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;
import kr.co.kworks.goodmorning.model.business_logic.Unlock;

@Singleton
public class Database extends SQLiteOpenHelper {
    private static final String DB_NAME = "forest_vehicle.db";
    // Version 8 exists in the project history. Repair those databases too.
    private static final int DB_VERSION = 7;

    @Inject
    public Database(@ApplicationContext Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createWiseTable(db);
        createDeviceInfoTable(db);
        createUser(db);
        createUnlock(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // SQLiteOpenHelper runs this in the same transaction as the version update.
        onCreate(db);

        Set<String> deviceColumns = getColumns(db, Column.device_info);
        addColumnIfMissing(db, Column.device_info, deviceColumns, Column.device_info_column_fcm_token, "TEXT");
        // An old phone number must never become an app authentication token.
        addColumnIfMissing(db, Column.device_info, deviceColumns, Column.device_info_app_token, "TEXT");

        Set<String> userColumns = getColumns(db, Column.user);
        addColumnIfMissing(db, Column.user, userColumns, Column.user_is_login, "INTEGER DEFAULT 0");

        Set<String> unlockColumns = getColumns(db, Column.unlock);
        addColumnIfMissing(db, Column.unlock, unlockColumns, Column.unlock_type, "INTEGER DEFAULT 1");
        addColumnIfMissing(db, Column.unlock, unlockColumns, Column.unlock_etc, "TEXT");
        addColumnIfMissing(db, Column.unlock, unlockColumns, Column.unlock_submit, "INTEGER DEFAULT 0");

        Set<String> wiseColumns = getColumns(db, Column.wise);
        if (!wiseColumns.contains(Column.wise_column_text) || !wiseColumns.contains(Column.wise_column_name)
                || !unlockColumns.contains(Column.unlock_datetime)) {
            throw new SQLiteException("Missing required columns in wise or unlock");
        }
    }

    private Set<String> getColumns(SQLiteDatabase db, String table) {
        Set<String> columns = new HashSet<>();
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int nameIndex = cursor.getColumnIndexOrThrow("name");
            while (cursor.moveToNext()) {
                columns.add(cursor.getString(nameIndex));
            }
        }
        if (columns.isEmpty()) {
            throw new SQLiteException("Missing table: " + table);
        }
        return columns;
    }

    private void addColumnIfMissing(SQLiteDatabase db, String table, Set<String> columns,
                                    String column, String definition) {
        if (!columns.contains(column)) {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    private void createWiseTable(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA,"CREATE TABLE IF NOT EXISTS %s(" +
            "%s TEXT PRIMARY KEY," +
            "%s TEXT NOT NULL);",
            Column.wise,
            Column.wise_column_text,
            Column.wise_column_name
        );
        db.execSQL(sql);
    }

    private void createDeviceInfoTable(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
            "%s TEXT," +
            "%s TEXT);",
            Column.device_info,
            Column.device_info_column_fcm_token,
            Column.device_info_app_token
        );

        db.execSQL(sql);
    }

    private void createUser(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
                "%s INTEGER DEFAULT 0);",
            Column.user,
            Column.user_is_login
        );

        db.execSQL(sql);
    }

    private void createUnlock(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
                "%s TEXT PRIMARY KEY," +
                "%s INTEGER DEFAULT 1," +
                "%s TEXT," +
                "%s INTEGER DEFAULT 0);",
            Column.unlock,
            Column.unlock_datetime,
            Column.unlock_type,
            Column.unlock_etc,
            Column.unlock_submit
        );

        db.execSQL(sql);
    }

    public Cursor selectCursor(String tableName, String[] columns, String columnForWhereClause, String[] valueForWhereClause, String groupBy, String having, String orderBy, String limit) {
        Cursor c = getReadableDatabase().query(
            tableName,
            columns/* null == all column*/,
            columnForWhereClause /* column for where clause*/,
            valueForWhereClause/* value for where clause*/,
            groupBy,
            having,
            orderBy,
            limit);
        return c;
    }

    // 직접 작성하여 delete 하는 함수
    public long delete(String tableName, String whereClause, String[] whereArgs) {
        Logger.getInstance().debug("db", "delete: " + tableName + " / " + whereClause + " " + whereArgs.toString());
        return getWritableDatabase().delete(tableName, whereClause, whereArgs); // success: bigger than 0, fail: 0
    }

    // ContentValue로 insert하는 함수
    public long insert(String tableName, ContentValues contentValues) {
        Logger.getInstance().debug("db", "insert: " + tableName + " / " + contentValues.toString());
        return getWritableDatabase().insert(tableName, null, contentValues); // 성공 시 0보다 큰 정수, 실패 시 -1 반환
    }

    public long update(String tableName, ContentValues contentValues, ContentValues whereValues) {
        SQLiteDatabase db = getWritableDatabase();

        // WHERE 절 생성
        StringBuilder whereClause = new StringBuilder();
        ArrayList<String> whereArgs = new ArrayList<>();
        for (String key : whereValues.keySet()) {
            if (whereClause.length() > 0) whereClause.append(" AND ");
            Object value = whereValues.get(key);
            if (value == null) {
                whereClause.append(key).append(" IS NULL");
            } else {
                whereClause.append(key).append("=?");
                whereArgs.add(String.valueOf(value));
            }
        }

        return db.update(tableName, contentValues, whereClause.toString(), whereArgs.toArray(new String[0]));
    }

    // 직접 작성하여 update하는 함수
    public int update(String tableName, ContentValues contentValue, String whereCluase, String[] whereArgs) {
        Logger.getInstance().debug("db", "update: " + tableName + " / " + contentValue.toString());
        return getWritableDatabase().update(tableName, contentValue, whereCluase, whereArgs);
    }

    public int getCountOfTable(String tableName){
        Cursor cursor = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + tableName , null);
        int count = 0;
        if (cursor.moveToNext()) {
            count = cursor.getInt(0);
        }

        cursor.close();
        return count;
    }

    /**
     * Save pushToken
     * @param token
     * @return success > 0, fail == -1
     */
    public long setPushToken(String token) {
        int count = getCountOfTable(Column.device_info);
        if (count == 0) { // 새로 추가
            ContentValues contentValues = new ContentValues();
            contentValues.put(Column.device_info_column_fcm_token, token);
            return insert(Column.device_info, contentValues);
        } else { // 수정
            try (Cursor cursor = selectCursor(Column.device_info, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    String appToken  = cursor.getString(cursor.getColumnIndexOrThrow(Column.device_info_app_token));
                    ContentValues cv = new ContentValues();
                    cv.put(Column.device_info_app_token, appToken);
                    cv.put(Column.device_info_column_fcm_token, token);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.device_info_app_token, appToken);
                    return update(Column.device_info, cv, whereCv);
                }
            }

        }
        return -1;
    }

    /**
     * Save app token
     * @param appToken
     * @return success > 0, fail == -1
     */
    public long setAppToken(String appToken) {
        int count = getCountOfTable(Column.device_info);
        if (count == 0) { // 새로 추가
            ContentValues contentValues = new ContentValues();
            contentValues.put(Column.device_info_app_token, appToken);
            return insert(Column.device_info, contentValues);
        } else { // 수정
            try (Cursor cursor = selectCursor(Column.device_info, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    String token = cursor.getString(cursor.getColumnIndexOrThrow(Column.device_info_column_fcm_token));
                    ContentValues cv = new ContentValues();
                    cv.put(Column.device_info_column_fcm_token, token);
                    cv.put(Column.device_info_app_token, appToken);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.device_info_column_fcm_token, token);
                    return update(Column.device_info, cv, whereCv);
                }
            }
        }
        return -1;
    }

    public String getAppToken() {
        try (Cursor cursor = selectCursor(Column.device_info, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(Column.device_info_app_token));
            }
        }
        return null;
    }

    public String getFcmToken() {
        try (Cursor cursor = selectCursor(Column.device_info, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(Column.device_info_column_fcm_token));
            }
        }
        return null;
    }

    public boolean isLogin() {
        try (Cursor cursor = selectCursor(Column.user, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getInt(cursor.getColumnIndexOrThrow(Column.user_is_login)) == 1;
            }
        }

        return false;
    }

    public void setLogin(boolean bool) {
        if (getCountOfTable(Column.user) == 0) {
            ContentValues cv = new ContentValues();
            cv.put(Column.user_is_login, bool ? 1:0);
            insert(Column.user, cv);
        } else {
            try (Cursor cursor = selectCursor(Column.user, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    int isLogin = cursor.getInt(cursor.getColumnIndexOrThrow(Column.user_is_login));

                    ContentValues cv = new ContentValues();
                    cv.put(Column.user_is_login, bool ? 1:0);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.user_is_login, isLogin);
                    update(Column.user, cv, whereCv);
                }
            }
        }
    }

    public Unlock getUnlockInfo() {
        try (
            Cursor cursor = selectCursor(
            Column.unlock,
            null,
            Column.unlock_submit + "=?",
            new String[]{"0"},
            null,
            null,
            String.format(Locale.KOREA, "%s asc", Column.unlock_datetime),
            "1")
        ) {
            if (cursor.moveToNext()) {
                String datetime = cursor.getString(cursor.getColumnIndexOrThrow(Column.unlock_datetime));
                int type = cursor.getInt(cursor.getColumnIndexOrThrow(Column.unlock_type));
                int submit = cursor.getInt(cursor.getColumnIndexOrThrow(Column.unlock_submit));
                String etc = cursor.getString(cursor.getColumnIndexOrThrow(Column.unlock_etc));
                Unlock unlock = new Unlock();
                unlock.datetime = datetime;
                unlock.submit = submit;
                unlock.type = type;
                unlock.etc = etc;
                return unlock;
            }
        }
        return null;
    }

    public int getUnlockCount() {
        int count = 0;

        try (Cursor cursor = selectCursor(
            Column.unlock,
            new String[]{"COUNT(*) AS cnt"},
            Column.unlock_submit + "=?",
            new String[]{"0"},
            null,
            null,
            null,
            null
        )) {
            if (cursor.moveToFirst()) {
                count = cursor.getInt(cursor.getColumnIndexOrThrow("cnt"));
            }
        }

        return count;
    }
}

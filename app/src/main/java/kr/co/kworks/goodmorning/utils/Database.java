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
    private static final int DB_VERSION = 8;

    @Inject
    public Database(@ApplicationContext Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createDeviceInfoTable(db);
        createUser(db);
        createUnlock(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // SQLiteOpenHelper runs this in the same transaction as the version update.
        migrateLegacySchema(db);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        // Older builds also used version 8, so onUpgrade can be skipped for their databases.
        if (db.isReadOnly() || !hasLegacyWiseTable(db)) return;

        db.beginTransaction();
        try {
            migrateLegacySchema(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private boolean hasLegacyWiseTable(SQLiteDatabase db) {
        try (Cursor cursor = db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'wise'", null)) {
            return cursor.moveToFirst();
        }
    }

    private void migrateLegacySchema(SQLiteDatabase db) {
        onCreate(db);

        Set<String> deviceColumns = getColumns(db, Column.DEVICE_INFO);
        addColumnIfMissing(db, Column.DEVICE_INFO, deviceColumns, Column.DEVICE_INFO_COLUMN_FCM_TOKEN, "TEXT");
        // An old phone number must never become an app authentication token.
        addColumnIfMissing(db, Column.DEVICE_INFO, deviceColumns, Column.DEVICE_INFO_APP_TOKEN, "TEXT");

        Set<String> userColumns = getColumns(db, Column.USER);
        addColumnIfMissing(db, Column.USER, userColumns, Column.USER_IS_LOGIN, "INTEGER DEFAULT 0");

        Set<String> unlockColumns = getColumns(db, Column.UNLOCK);
        addColumnIfMissing(db, Column.UNLOCK, unlockColumns, Column.UNLOCK_TYPE, "INTEGER DEFAULT 1");
        addColumnIfMissing(db, Column.UNLOCK, unlockColumns, Column.UNLOCK_ETC, "TEXT");
        addColumnIfMissing(db, Column.UNLOCK, unlockColumns, Column.UNLOCK_SUBMIT, "INTEGER DEFAULT 0");

        if (!unlockColumns.contains(Column.UNLOCK_DATETIME)) {
            throw new SQLiteException("Missing required datetime column in unlock");
        }
        db.execSQL("DROP TABLE IF EXISTS wise");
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

    private void createDeviceInfoTable(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
            "%s TEXT," +
            "%s TEXT);",
            Column.DEVICE_INFO,
            Column.DEVICE_INFO_COLUMN_FCM_TOKEN,
            Column.DEVICE_INFO_APP_TOKEN
        );

        db.execSQL(sql);
    }

    private void createUser(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
                "%s INTEGER DEFAULT 0);",
            Column.USER,
            Column.USER_IS_LOGIN
        );

        db.execSQL(sql);
    }

    private void createUnlock(SQLiteDatabase db) {
        String sql = String.format(Locale.KOREA, "CREATE TABLE IF NOT EXISTS %s(" +
                "%s TEXT PRIMARY KEY," +
                "%s INTEGER DEFAULT 1," +
                "%s TEXT," +
                "%s INTEGER DEFAULT 0);",
            Column.UNLOCK,
            Column.UNLOCK_DATETIME,
            Column.UNLOCK_TYPE,
            Column.UNLOCK_ETC,
            Column.UNLOCK_SUBMIT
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
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + tableName, null)) {
            return cursor.moveToNext() ? cursor.getInt(0) : 0;
        }
    }

    /**
     * Save pushToken
     * @param token
     * @return success > 0, fail == -1
     */
    public long setPushToken(String token) {
        int count = getCountOfTable(Column.DEVICE_INFO);
        if (count == 0) { // 새로 추가
            ContentValues contentValues = new ContentValues();
            contentValues.put(Column.DEVICE_INFO_COLUMN_FCM_TOKEN, token);
            return insert(Column.DEVICE_INFO, contentValues);
        } else { // 수정
            try (Cursor cursor = selectCursor(Column.DEVICE_INFO, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    String appToken  = cursor.getString(cursor.getColumnIndexOrThrow(Column.DEVICE_INFO_APP_TOKEN));
                    ContentValues cv = new ContentValues();
                    cv.put(Column.DEVICE_INFO_APP_TOKEN, appToken);
                    cv.put(Column.DEVICE_INFO_COLUMN_FCM_TOKEN, token);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.DEVICE_INFO_APP_TOKEN, appToken);
                    return update(Column.DEVICE_INFO, cv, whereCv);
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
        int count = getCountOfTable(Column.DEVICE_INFO);
        if (count == 0) { // 새로 추가
            ContentValues contentValues = new ContentValues();
            contentValues.put(Column.DEVICE_INFO_APP_TOKEN, appToken);
            return insert(Column.DEVICE_INFO, contentValues);
        } else { // 수정
            try (Cursor cursor = selectCursor(Column.DEVICE_INFO, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    String token = cursor.getString(cursor.getColumnIndexOrThrow(Column.DEVICE_INFO_COLUMN_FCM_TOKEN));
                    ContentValues cv = new ContentValues();
                    cv.put(Column.DEVICE_INFO_COLUMN_FCM_TOKEN, token);
                    cv.put(Column.DEVICE_INFO_APP_TOKEN, appToken);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.DEVICE_INFO_COLUMN_FCM_TOKEN, token);
                    return update(Column.DEVICE_INFO, cv, whereCv);
                }
            }
        }
        return -1;
    }

    public String getAppToken() {
        try (Cursor cursor = selectCursor(Column.DEVICE_INFO, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(Column.DEVICE_INFO_APP_TOKEN));
            }
        }
        return null;
    }

    public String getFcmToken() {
        try (Cursor cursor = selectCursor(Column.DEVICE_INFO, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(Column.DEVICE_INFO_COLUMN_FCM_TOKEN));
            }
        }
        return null;
    }

    public boolean isLogin() {
        try (Cursor cursor = selectCursor(Column.USER, null, null, null, null, null, null, "1")) {
            if (cursor.moveToNext()) {
                return cursor.getInt(cursor.getColumnIndexOrThrow(Column.USER_IS_LOGIN)) == 1;
            }
        }

        return false;
    }

    public void setLogin(boolean bool) {
        if (getCountOfTable(Column.USER) == 0) {
            ContentValues cv = new ContentValues();
            cv.put(Column.USER_IS_LOGIN, bool ? 1:0);
            insert(Column.USER, cv);
        } else {
            try (Cursor cursor = selectCursor(Column.USER, null, null, null, null, null, null, "1")) {
                if (cursor.moveToNext()) {
                    int isLogin = cursor.getInt(cursor.getColumnIndexOrThrow(Column.USER_IS_LOGIN));

                    ContentValues cv = new ContentValues();
                    cv.put(Column.USER_IS_LOGIN, bool ? 1:0);

                    ContentValues whereCv = new ContentValues();
                    whereCv.put(Column.USER_IS_LOGIN, isLogin);
                    update(Column.USER, cv, whereCv);
                }
            }
        }
    }

    public Unlock getUnlockInfo() {
        try (
            Cursor cursor = selectCursor(
            Column.UNLOCK,
            null,
            Column.UNLOCK_SUBMIT + "=?",
            new String[]{"0"},
            null,
            null,
            String.format(Locale.KOREA, "%s asc", Column.UNLOCK_DATETIME),
            "1")
        ) {
            if (cursor.moveToNext()) {
                String datetime = cursor.getString(cursor.getColumnIndexOrThrow(Column.UNLOCK_DATETIME));
                int type = cursor.getInt(cursor.getColumnIndexOrThrow(Column.UNLOCK_TYPE));
                int submit = cursor.getInt(cursor.getColumnIndexOrThrow(Column.UNLOCK_SUBMIT));
                String etc = cursor.getString(cursor.getColumnIndexOrThrow(Column.UNLOCK_ETC));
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
            Column.UNLOCK,
            new String[]{"COUNT(*) AS cnt"},
            Column.UNLOCK_SUBMIT + "=?",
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

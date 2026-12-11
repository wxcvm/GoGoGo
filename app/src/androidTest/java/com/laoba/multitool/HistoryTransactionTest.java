package com.laoba.multitool;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.laoba.multitool.database.DataBaseHistoryLocation;
import com.laoba.multitool.database.DataBaseHistorySearch;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class HistoryTransactionTest {
    private Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    @Test
    public void invalidLocationReplacementKeepsOldRecord() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null);
             DataBaseHistoryLocation helper = new DataBaseHistoryLocation(context())) {
            helper.onCreate(db);
            ContentValues old = new ContentValues();
            old.put(DataBaseHistoryLocation.DB_COLUMN_LOCATION, "test");
            old.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_WGS84, "0");
            old.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_WGS84, "0");
            old.put(DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP, 2200000000L);
            old.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_CUSTOM, "0");
            old.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_CUSTOM, "0");
            db.insertOrThrow(DataBaseHistoryLocation.TABLE_NAME, null, old);

            ContentValues invalid = new ContentValues(old);
            invalid.remove(DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP);
            DataBaseHistoryLocation.saveHistoryLocation(db, invalid);
            try (Cursor cursor = db.query(DataBaseHistoryLocation.TABLE_NAME, null,
                    null, null, null, null, null)) {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                assertEquals(2200000000L, cursor.getLong(cursor.getColumnIndexOrThrow(
                        DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP)));
            }
        }
    }

    @Test
    public void invalidSearchReplacementKeepsOldRecord() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null);
             DataBaseHistorySearch helper = new DataBaseHistorySearch(context())) {
            helper.onCreate(db);
            ContentValues old = new ContentValues();
            old.put(DataBaseHistorySearch.DB_COLUMN_KEY, "test");
            old.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, 2200000000L);
            old.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, 0);
            db.insertOrThrow(DataBaseHistorySearch.TABLE_NAME, null, old);

            ContentValues invalid = new ContentValues(old);
            invalid.remove(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP);
            DataBaseHistorySearch.saveHistorySearch(db, invalid);
            try (Cursor cursor = db.query(DataBaseHistorySearch.TABLE_NAME, null,
                    null, null, null, null, null)) {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                assertEquals(2200000000L, cursor.getLong(cursor.getColumnIndexOrThrow(
                        DataBaseHistorySearch.DB_COLUMN_TIMESTAMP)));
            }
        }
    }

    @Test
    public void validSearchReplacementKeepsOnlyUpdatedRecord() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null);
             DataBaseHistorySearch helper = new DataBaseHistorySearch(context())) {
            helper.onCreate(db);
            ContentValues values = new ContentValues();
            values.put(DataBaseHistorySearch.DB_COLUMN_KEY, "test");
            values.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, 2200000000L);
            values.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, 0);
            DataBaseHistorySearch.saveHistorySearch(db, values);
            values.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, 2200000001L);
            DataBaseHistorySearch.saveHistorySearch(db, values);
            try (Cursor cursor = db.query(DataBaseHistorySearch.TABLE_NAME, null,
                    null, null, null, null, null)) {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                assertEquals(2200000001L, cursor.getLong(cursor.getColumnIndexOrThrow(
                        DataBaseHistorySearch.DB_COLUMN_TIMESTAMP)));
            }
        }
    }

    @Test
    public void validLocationReplacementKeepsOnlyUpdatedRecord() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null);
             DataBaseHistoryLocation helper = new DataBaseHistoryLocation(context())) {
            helper.onCreate(db);
            ContentValues values = new ContentValues();
            values.put(DataBaseHistoryLocation.DB_COLUMN_LOCATION, "old");
            values.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_WGS84, "0");
            values.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_WGS84, "0");
            values.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_CUSTOM, "0");
            values.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_CUSTOM, "0");
            values.put(DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP, 2200000000L);
            DataBaseHistoryLocation.saveHistoryLocation(db, values);
            values.put(DataBaseHistoryLocation.DB_COLUMN_LOCATION, "new");
            DataBaseHistoryLocation.saveHistoryLocation(db, values);
            try (Cursor cursor = db.query(DataBaseHistoryLocation.TABLE_NAME, null,
                    null, null, null, null, null)) {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                assertEquals("new", cursor.getString(cursor.getColumnIndexOrThrow(
                        DataBaseHistoryLocation.DB_COLUMN_LOCATION)));
            }
        }
    }
}

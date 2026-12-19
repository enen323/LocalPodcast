package com.localpodcast.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 验证 Room annotationProcessor 链路可用：生成的 {@code AppDatabase_Impl} 能真正建库建表。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppDatabaseTest {

    private AppDatabase database;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void databaseIsCreatedSuccessfully() {
        assertNotNull(database);
        assertNotNull(database.getOpenHelper().getWritableDatabase());
    }

    @Test
    public void placeholderTableIsCreatedAndWritable() {
        SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();

        sqlite.execSQL("INSERT INTO m0_placeholder (id) VALUES (1)");

        try (Cursor cursor = sqlite.query("SELECT id FROM m0_placeholder")) {
            assertTrue(cursor.moveToFirst());
            assertEquals(1L, cursor.getLong(0));
        }
    }
}

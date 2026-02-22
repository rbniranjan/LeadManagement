package com.krishigyan.LeadManagement.data.local.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.krishigyan.LeadManagement.data.local.dao.FollowUpDao;
import com.krishigyan.LeadManagement.data.local.dao.LeadDao;
import com.krishigyan.LeadManagement.data.local.dao.StudentDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskDao;
import com.krishigyan.LeadManagement.data.local.dao.TaskStatusLogDao;
import com.krishigyan.LeadManagement.data.local.dao.UserDao;
import com.krishigyan.LeadManagement.data.local.entity.FollowUpEntity;
import com.krishigyan.LeadManagement.data.local.entity.LeadEntity;
import com.krishigyan.LeadManagement.data.local.entity.StudentEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskEntity;
import com.krishigyan.LeadManagement.data.local.entity.TaskStatusLogEntity;
import com.krishigyan.LeadManagement.data.local.entity.UserEntity;
import com.krishigyan.LeadManagement.utils.Constants;

@Database(
        entities = {
                LeadEntity.class,
                StudentEntity.class,
                FollowUpEntity.class,
                TaskEntity.class,
                TaskStatusLogEntity.class,
                UserEntity.class
        },
        version = 3,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;
    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE leads ADD COLUMN activeTaskServerId TEXT");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_leads_activeTaskServerId " +
                    "ON leads(activeTaskServerId)");

            database.execSQL("ALTER TABLE task_status_logs ADD COLUMN taskServerId TEXT");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_task_status_logs_taskServerId " +
                    "ON task_status_logs(taskServerId)");
        }
    };

    public abstract LeadDao leadDao();

    public abstract StudentDao studentDao();

    public abstract FollowUpDao followUpDao();

    public abstract TaskDao taskDao();

    public abstract TaskStatusLogDao taskStatusLogDao();

    public abstract UserDao userDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    Constants.DB_NAME
                            )
                            .addMigrations(MIGRATION_2_3)
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}

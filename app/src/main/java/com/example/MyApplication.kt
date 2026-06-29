package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.LockerDatabase
import com.example.data.LockerRepository

class MyApplication : Application() {
    
    val database: LockerDatabase by lazy {
        Room.databaseBuilder(
            this,
            LockerDatabase::class.java,
            "sego_locker_database.db"
        )
        .fallbackToDestructiveMigration()
        .build()
    }
    
    val repository: LockerRepository by lazy {
        LockerRepository(database.lockerDao)
    }
}

package com.khomenote.di

import android.content.Context
import com.khomenote.data.local.AppDatabase
import com.khomenote.data.local.entity.CategoryEntity
import com.khomenote.data.repository.AssetRepository
import com.khomenote.data.repository.CategoryRepository
import com.khomenote.data.repository.ConsumableItemRepository
import com.khomenote.data.repository.RepairRecordRepository
import com.khomenote.data.repository.ReplacementRecordRepository
import com.khomenote.photo.PhotoStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.khomenote.R

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.getInstance(context)
    val assetRepository: AssetRepository = AssetRepository(database.assetDao())
    val consumableItemRepository: ConsumableItemRepository = ConsumableItemRepository(database.consumableItemDao())
    val replacementRecordRepository: ReplacementRecordRepository = ReplacementRecordRepository(database.replacementRecordDao())
    val categoryRepository: CategoryRepository = CategoryRepository(database.categoryDao())
    val repairRecordRepository: RepairRecordRepository = RepairRecordRepository(database.repairRecordDao())
    val photoStorage: PhotoStorage = PhotoStorage(context)

    init {
        // RoomDatabase.Callback.onCreate()는 DB 파일이 처음 만들어질 때만 한 번 불리고,
        // fallbackToDestructiveMigration으로 기존 파일 안의 테이블만 새로 만드는 경우에는
        // 다시 불리지 않는다 — 그래서 여기서 "카테고리가 비어있으면 채운다" 방식으로 시드한다.
        // AppContainer가 프로세스당 한 번만 생성되고, 비어있을 때만 채우므로 중복 삽입 걱정 없다.
        CoroutineScope(Dispatchers.IO).launch {
            // 기본 카테고리 이름은 처음 만들 때의 앱 언어로 넣는다(이후엔 사용자 데이터라 다시 번역하지 않는다).
            if (categoryRepository.getAll().first().isEmpty()) {
                categoryRepository.save(CategoryEntity(name = context.getString(R.string.seed_category_appliances), emoji = "🔌", sortOrder = 0))
                categoryRepository.save(CategoryEntity(name = context.getString(R.string.seed_category_car), emoji = "🚗", sortOrder = 1))
                categoryRepository.save(CategoryEntity(name = context.getString(R.string.seed_category_cards), emoji = "💳", sortOrder = 2))
            }
        }
    }

    companion object {
        @Volatile private var instance: AppContainer? = null

        fun getInstance(context: Context): AppContainer =
            instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
    }
}

package com.yurii.sip
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.*

@Entity(tableName = "glass", primaryKeys = ["date", "idx"]) data class Glass(val date: String, val idx: Int, val at: Long)
@Entity(tableName = "drink") data class Drink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val date: String, val at: Long,
    val type: String, val doseG: Float?, val yieldOut: Float?, val caffeineMg: Int)
@Entity(tableName = "day") data class Day(@PrimaryKey val date: String, val target: Int)
data class DayStat(val date: String, val target: Int, val done: Int, val mg: Int, val ml: Int)

@Dao interface SipDao {
    @Query("SELECT * FROM glass WHERE date=:d") fun glasses(d: String): Flow<List<Glass>>
    @Query("SELECT * FROM drink WHERE date=:d ORDER BY at") fun drinks(d: String): Flow<List<Drink>>
    @Query("""SELECT date, target,
        (SELECT COUNT(*) FROM glass g WHERE g.date=day.date) AS done,
        (SELECT COALESCE(SUM(caffeineMg),0) FROM drink k WHERE k.date=day.date) AS mg,
        CAST((SELECT COALESCE(SUM(yieldOut),0) FROM drink k WHERE k.date=day.date) AS INTEGER) AS ml
        FROM day ORDER BY date DESC""") fun stats(): Flow<List<DayStat>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(g: Glass)
    @Query("DELETE FROM glass WHERE date=:d AND idx=:i") suspend fun remove(d: String, i: Int)
    @Insert suspend fun add(k: Drink)
    @Delete suspend fun remove(k: Drink)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(day: Day)
}
// Schema v1. When it changes: bump version and register a Migration in Store.db (schemas are exported).
@Database(entities = [Glass::class, Drink::class, Day::class], version = 1)
abstract class Db : RoomDatabase() { abstract fun dao(): SipDao }

private val Context.ds by preferencesDataStore("profile")

object Store {
    @Volatile private var inst: Db? = null
    fun db(c: Context) = inst ?: synchronized(this) {
        inst ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "sip.db").build().also { inst = it }
    }
    fun dao(c: Context) = db(c).dao()
    private val ON = booleanPreferencesKey("on")
    private val INTS = listOf("age", "weight", "target", "wake", "sleep", "interval", "teaMl", "teaMg").map { intPreferencesKey(it) }
    private val MGG = floatPreferencesKey("mgPerG")
    fun profile(c: Context): Flow<Profile> = c.ds.data.map { s ->
        val d = Profile()
        val v = listOf(d.age, d.weight, d.target, d.wake, d.sleep, d.interval, d.teaMl, d.teaMg)
            .mapIndexed { i, def -> s[INTS[i]] ?: def }
        Profile(s[ON] ?: false, v[0], v[1], v[2], v[3], v[4], v[5], s[MGG] ?: d.mgPerG, v[6], v[7])
    }
    suspend fun save(c: Context, p: Profile) {
        c.ds.edit { s ->
            s[ON] = p.onboarded; s[MGG] = p.mgPerG
            listOf(p.age, p.weight, p.target, p.wake, p.sleep, p.interval, p.teaMl, p.teaMg)
                .forEachIndexed { i, v -> s[INTS[i]] = v }
        }
    }
}

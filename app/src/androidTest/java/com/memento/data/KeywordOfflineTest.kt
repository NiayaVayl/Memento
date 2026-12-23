package com.memento.data

import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.data.title.BgeEncoder
import com.memento.domain.usecase.KeywordExtractor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordOfflineTest {
    @Test
    fun bundledEncoderWithoutInternetPermission() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission("android.permission.INTERNET"))
        val started = SystemClock.elapsedRealtime()
        BgeEncoder(context.assets).use { model ->
            Log.i("KeywordBench", "init ms=" + (SystemClock.elapsedRealtime() - started))
            val extractor = KeywordExtractor(model::encode)
            val manifest = InstrumentationRegistry.getInstrumentation().context.assets
                .open("phase8/manifest.json").bufferedReader().use { org.json.JSONArray(it.readText()) }
            val recordings = (0 until manifest.length()).map { manifest.getJSONObject(it) }
                .associate { it.getString("id") to it.getString("reference") }
            val samples = listOf(
                "自己找去了神感觉现在还挺好。",
                "今天试了两种语音识别的解码策略。就立刻输出速度快，但容易漏字。明天再比较速度和准确率，选一个适合离线语音识别的方案。",
                "嗯，关于周末露营计划，周六早上八点在公园门口集合。记得带上帐篷和野餐垫，回程顺路去看日落。",
                "明天讨论语音识别的解码策略，比较速度和准确率。周末露营要检查帐篷和睡袋，提前确认营地和天气。",
                "下午去朋友家喝茶。周末露营需要防雨，帐篷要加防水布，下雨的露营装备得带齐，再准备一套干衣服。",
                recordings.getValue("zh_01"),
                recordings.getValue("zh_05"),
                recordings.getValue("zh_10"),
                recordings.getValue("zh_23"),
                recordings.getValue("zh_17"),
            )
            val tags = samples.mapIndexed { index, text ->
                val start = SystemClock.elapsedRealtime()
                val terms = extractor.extract(text)
                Log.i("KeywordBench", "sample=$index ms=" + (SystemClock.elapsedRealtime() - start) + " terms=$terms")
                terms
            }
            assertTrue(tags.first().isEmpty())
            assertTrue(tags[5].isEmpty())
            assertTrue(tags.filterIndexed { i, _ -> i != 0 && i != 5 }.all { it.size in 2..4 && it.distinct().size == it.size })
            assertTrue(tags[1].containsAll(listOf("语音识别", "解码策略", "速度与准确率")))
            assertTrue(tags[2].any { "露营" in it })
            assertTrue(tags[3].any { "识别" in it || "解码" in it })
            assertTrue(tags[3].any { "露营" in it || it == "帐篷" || it == "睡袋" || it == "营地" })
            assertTrue(tags[4].any { "露营" in it })
            assertTrue(tags[6].any { it == "创造力" || it == "独创性" })
            assertTrue(tags[7].any { it == "摩尔多瓦" || it == "罗马尼亚语" })
            assertTrue(tags[8].any { "天气" in it })
            assertTrue(tags[9].containsAll(listOf("物质", "原子")))
        }
    }
}

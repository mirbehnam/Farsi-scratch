package ir.behnamapps.fascratch.editor

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ir.behnamapps.fascratch.MainActivity
import ir.behnamapps.fascratch.ScratchScreen
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class GalleryNamesDeviceTest {
    @Test fun longNamesFitFixedCardsInBothEditors() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (engine in EditorEngine.entries) ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var owner: MainActivity
            lateinit var fixture: File
            lateinit var namesFile: File
            var priorNames: ByteArray? = null
            val name = "DownloadedFixture-${System.nanoTime()}"
            val displayName = "اسپرایت آزمایشی $name"
            scenario.onActivity { activity ->
                owner = activity
                activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val entries = mutableMapOf<String, ByteArray>()
                ZipInputStream(activity.assets.open("turbobuild/packager/example.sb3")).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) { if (!entry.isDirectory) entries[entry.name] = zip.readBytes(); entry = zip.nextEntry }
                }
                val sprite = JSONObject(String(entries.remove("project.json")!!, Charsets.UTF_8)).getJSONArray("targets").getJSONObject(1).put("name", name)
                val handler = DownloadedSpritesPathHandler(activity)
                fixture = File(handler.directory, "$name.sprite3")
                ZipOutputStream(fixture.outputStream()).use { zip ->
                    zip.putNextEntry(ZipEntry("sprite.json")); zip.write(sprite.toString().toByteArray()); zip.closeEntry()
                    entries.forEach { (path, bytes) -> zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry() }
                }
                namesFile = File(handler.directory, "names.json")
                priorNames = if (namesFile.exists()) namesFile.readBytes() else null
                val names = priorNames?.let { JSONObject(it.toString(Charsets.UTF_8)) } ?: JSONObject()
                names.put(fixture.name, JSONObject().put("en", name).put("fa", displayName).put("ar", displayName))
                namesFile.writeText(names.toString())
                val catalog = JSONArray(handler.handle("catalog.json").data.bufferedReader().readText())
                assertTrue((0 until catalog.length()).any { catalog.getJSONObject(it).getString("name") == name })
                assertArrayEquals(fixture.readBytes(), handler.handle("sprite/${fixture.name}").data.readBytes())
                assertEquals(404, handler.handle("sprite/../outside.sprite3").statusCode)
                assertTrue(handler.handle("preview/${fixture.name}").data.readBytes().isNotEmpty())
                activity.setContent { ScratchScreen(activity, engine, {}, {}) }
            }
            try {
                fun descendants(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { descendants(v.getChildAt(it)) } else emptyList()
                fun evaluate(script: String): String? {
                    val result = AtomicReference<String?>()
                    instrumentation.runOnMainSync { descendants(owner.window.decorView).filterIsInstance<WebView>().firstOrNull()?.evaluateJavascript(script) { result.set(it) } }
                    val end = SystemClock.elapsedRealtime() + 3000
                    while (result.get() == null && SystemClock.elapsedRealtime() < end) Thread.sleep(30)
                    return result.get()
                }
                fun await(script: String) {
                    val end = SystemClock.elapsedRealtime() + 90000
                    while (SystemClock.elapsedRealtime() < end) { if (evaluate(script) == "true") return; Thread.sleep(100) }
                    error("Downloaded sprite test failed in $engine: $script; DOM=" + evaluate("JSON.stringify({origin:location.origin,bridge:typeof AndroidProjectSaver,probe:window.__downloadedProbe,head:document.body.innerText.slice(0,1400),tail:document.body.innerText.slice(-500)})"))
                }
                await("""(()=>{for(const b of document.querySelectorAll('button')){let f=b[Object.keys(b).find(k=>k.startsWith('__reactFiber$'))];while(f){if(f.memoizedProps?.vm)window.vm=f.memoizedProps.vm;if(f.memoizedProps?.store?.getState)window.ReduxStore=f.memoizedProps.store;f=f.return;}}return Boolean(window.vm&&window.ReduxStore&&vm.runtime.targets.length>1&&vm.editingTarget&&typeof AndroidScratchLoadProjectUrl==='function');})()""")
                for (modal in listOf("spriteLibrary", "soundLibrary")) {
                    if (modal == "soundLibrary") {
                        evaluate("document.querySelectorAll('[role=tab]')[0].click();true")
                        Thread.sleep(200)
                        evaluate("document.querySelectorAll('[role=tab]')[2].click();true")
                        Thread.sleep(1000)
                    }
                    evaluate("ReduxStore.dispatch({type:'scratch-gui/modals/OPEN_MODAL',modal:'$modal'});true")
                    await("document.querySelector('[class*=library-item-name-measure]')!==null")
                    evaluate("""(()=>{const probe=document.querySelector('[class*=library-item-name-measure]');const label=probe.parentElement;const card=label.closest('button,[role=button]');window.__nameCard=card;window.__nameLabel=label;window.__before=card.getBoundingClientRect().toJSON();probe.textContent='صدای حرکت شخصیت در جنگل';label.querySelector('[class*=library-item-name-text]').textContent=probe.textContent;return true;})()""")
                    await("__nameLabel.className.includes('library-item-name-wrapped')")
                    await("""(()=>{const r=__nameCard.getBoundingClientRect(),n=__nameLabel.getBoundingClientRect(),s=getComputedStyle(__nameLabel);return r.width===__before.width&&r.height===__before.height&&parseFloat(s.fontSize)<16&&n.height<=parseFloat(s.lineHeight)*2+1&&n.bottom<=r.bottom;})()""")
                    if (engine == EditorEngine.TURBO && modal == "soundLibrary") {
                        for (locale in listOf("fa", "ar", "en")) {
                            evaluate("ReduxStore.dispatch({type:'scratch-gui/locales/SELECT_LOCALE',locale:'$locale'});true")
                            await("""(()=>{const f=document.querySelector('[class*=favorite-container]');f.style.display='block';const c=f.closest('[role=button]');const p=c.querySelector('[class*=play-button_play-button]');if(!p)return false;const a=f.getBoundingClientRect(),b=p.getBoundingClientRect();return a.right<=b.left||b.right<=a.left;})()""")
                        }
                    }
                    evaluate("ReduxStore.dispatch({type:'scratch-gui/modals/CLOSE_MODAL',modal:'$modal'});true")
                }
            } finally { fixture.delete(); if (priorNames == null) namesFile.delete() else namesFile.writeBytes(priorNames!!) }
        }
    }
}

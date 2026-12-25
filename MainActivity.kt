package com.dozax.editor

import android.content.ContentValues
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.ViewGroup.LayoutParams
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.media3.common.*
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.*
import androidx.media3.transformer.*
import java.io.File
import java.io.OutputStream
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private var photo: Bitmap? = null
    private var photoUri: Uri? = null
    private var clips = listOf<Uri>()
    private var turns = 0
    private var bright = 100; private var contrast = 100; private var sat = 100; private var warm = 100
    private var start = 0; private var end = 100; private var speed = 100
    private var bw = false
    private val heights = listOf(720, 1080, 1440, 2160, 4320)
    private lateinit var preview: ImageView
    private lateinit var status: TextView
    private lateinit var resolution: Spinner
    private lateinit var exportButton: Button
    private lateinit var box: LinearLayout

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::loadPhoto) }
    private val pickVideos = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) { keep(it); clips = it; showClips() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 40, 28, 48) }
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(10, 12, 20)); addView(box) })
        box.addView(TextView(this).apply {
            text = "DOZAX EDITOR"
            setTextColor(Color.rgb(238, 190, 105)); textSize = 28f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setPadding(0, 8, 0, 4)
        })
        box.addView(TextView(this).apply {
            text = "PHOTO  •  VIDEO  •  CREATIVE STUDIO"
            setTextColor(Color.rgb(155, 164, 183)); textSize = 11f
            setPadding(0, 0, 0, 20)
        })
        val langs = LinearLayout(this)
        listOf("en" to "English", "ar" to "العربية", "ckb" to "کوردی").forEach { (tag, name) ->
            langs.addView(button(name) { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) })
        }
        box.addView(langs)
        preview = ImageView(this).apply { adjustViewBounds = true; maxHeight = 800 }
        box.addView(preview, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        status = TextView(this).apply { setTextColor(Color.rgb(230, 190, 110)); textSize = 16f }
        box.addView(status)

        section("PHOTO STUDIO")
        box.addView(button(getString(R.string.photo)) { pickPhoto.launch(arrayOf("image/*")) })
        slider(R.string.bright, 0, 200, 100) { bright = it; refresh() }
        slider(R.string.contrast, 0, 200, 100) { contrast = it; refresh() }
        slider(R.string.sat, 0, 200, 100) { sat = it; refresh() }
        slider(R.string.warm, 50, 150, 100) { warm = it; refresh() }
        box.addView(button(getString(R.string.rotate)) { turns = (turns + 1) % 4; photo = photo?.let { rotate(it, 90f) }; refresh() })
        box.addView(button(getString(R.string.save)) { savePhoto() })
        box.addView(button(getString(R.string.reset)) { resetPhotoAdjustments() })

        section("VIDEO STUDIO")
        box.addView(button(getString(R.string.video)) { pickVideos.launch(arrayOf("video/*")) })
        box.addView(button(getString(R.string.clearVideos)) { clips = emptyList(); status.text = getString(R.string.noClips) })
        slider(R.string.start, 0, 99, 0) { start = it }
        slider(R.string.end, 1, 100, 100) { end = it }
        slider(R.string.speed, 10, 1000, 100) { speed = it }
        box.addView(CheckBox(this).apply { setText(R.string.bw); setTextColor(Color.WHITE); setOnCheckedChangeListener { _, v -> bw = v } })
        box.addView(TextView(this).apply { setText(R.string.res); setTextColor(Color.WHITE) })
        resolution = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, heights.map { "${it}p" })
            setSelection(1)
        }
        box.addView(resolution)
        exportButton = button(getString(R.string.export)) { exportVideo() }
        box.addView(exportButton)

        state?.getString("photo")?.let { loadPhoto(Uri.parse(it)) }
        state?.getStringArrayList("clips")?.let { list -> clips = list.map(Uri::parse); if (clips.isNotEmpty()) showClips() }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("photo", photoUri?.toString())
        out.putStringArrayList("clips", ArrayList(clips.map { it.toString() }))
    }

    private fun section(label: String) {
        box.addView(TextView(this).apply {
            text = label; setTextColor(Color.rgb(238, 190, 105)); textSize = 13f
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, 24, 0, 8)
        })
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 14f
        setTextColor(Color.rgb(245, 241, 232))
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(39, 45, 62))
        setOnClickListener { action() }
    }

    private fun resetPhotoAdjustments() {
        bright = 100; contrast = 100; sat = 100; warm = 100
        preview.colorFilter = null
        status.text = getString(R.string.adjustmentsReset)
        // Rebuild the controls so their displayed values match the reset state.
        recreate()
    }

    private fun slider(label: Int, min: Int, max: Int, value: Int, change: (Int) -> Unit) {
        val title = TextView(this).apply { setTextColor(Color.WHITE); text = "${getString(label)}: $value" }
        box.addView(title)
        box.addView(SeekBar(this).apply {
            this.min = min; this.max = max; progress = value
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) { title.text = "${getString(label)}: $p"; change(p) }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        })
    }

    private fun keep(uris: List<Uri>) = uris.forEach {
        runCatching { contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private fun rotate(b: Bitmap, degrees: Float) =
        Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees) }, true)

    private fun loadPhoto(uri: Uri) {
        try {
            keep(listOf(uri))
            if (uri != photoUri) turns = 0
            val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { d, _, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            photo = if (turns == 0) decoded else rotate(decoded, turns * 90f)
            photoUri = uri
            preview.setImageBitmap(photo)
            refresh()
        } catch (e: Throwable) { status.setText(R.string.failed) }
    }

    private fun filter(): ColorMatrixColorFilter {
        val m = ColorMatrix().apply { setSaturation(sat / 100f) }
        val c = contrast / 100f
        val shift = 128f * (1 - c) + (bright - 100) * 1.28f
        val w = warm / 100f
        m.postConcat(ColorMatrix(floatArrayOf(
            c * w, 0f, 0f, 0f, shift,
            0f, c, 0f, 0f, shift,
            0f, 0f, c * (2 - w), 0f, shift,
            0f, 0f, 0f, 1f, 0f)))
        return ColorMatrixColorFilter(m)
    }

    private fun refresh() { preview.colorFilter = filter() }

    private fun showClips() { status.text = "${getString(R.string.clips)}: ${clips.size}" }

    private fun toGallery(collection: Uri, name: String, mime: String, dir: String, write: (OutputStream) -> Unit) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/DOZAX")
        }
        val uri = contentResolver.insert(collection, values) ?: error("insert failed")
        try { contentResolver.openOutputStream(uri)!!.use(write) }
        catch (e: Throwable) { contentResolver.delete(uri, null, null); throw e }
    }

    private fun savePhoto() {
        val source = photo ?: return
        val paint = Paint().apply { colorFilter = filter() }
        thread {
            val ok = runCatching {
                val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                Canvas(out).drawBitmap(source, 0f, 0f, paint)
                toGallery(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "dozax_${System.currentTimeMillis()}.png", "image/png", "Pictures") {
                    check(out.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }.isSuccess
            runOnUiThread { status.setText(if (ok) R.string.saved else R.string.failed) }
        }
    }

    private fun duration(uri: Uri): Long {
        val r = android.media.MediaMetadataRetriever()
        return try {
            r.setDataSource(this, uri)
            r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        } finally { r.release() }
    }

    private fun exportVideo() {
        if (clips.isEmpty()) { status.setText(R.string.noClips); return }
        try {
            require(end > start) { "End must be after start" }
            val rate = speed / 100f
            val items = clips.map { uri ->
                val length = duration(uri)
                val media = MediaItem.Builder().setUri(uri).setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(length * start / 100)
                        .setEndPositionMs(length * end / 100).build()).build()
                val video = mutableListOf<Effect>()
                if (speed != 100) video.add(SpeedChangeEffect(rate))
                if (bw) video.add(RgbFilter.createGrayscaleFilter())
                video.add(Presentation.createForHeight(heights[resolution.selectedItemPosition]))
                val audio = SonicAudioProcessor().apply { setSpeed(rate) }
                EditedMediaItem.Builder(media).setEffects(Effects(listOf(audio), video)).build()
            }
            val temp = File(cacheDir, "export.mp4").apply { delete() }
            val transformer = Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) {
                        thread {
                            val ok = runCatching {
                                toGallery(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "dozax_${System.currentTimeMillis()}.mp4", "video/mp4", "Movies") { out ->
                                    temp.inputStream().use { it.copyTo(out) }
                                }
                            }.isSuccess
                            temp.delete()
                            runOnUiThread { status.setText(if (ok) R.string.saved else R.string.failed); exportButton.isEnabled = true }
                        }
                    }
                    override fun onError(composition: Composition, result: ExportResult, e: ExportException) {
                        status.text = "${getString(R.string.failed)}: ${e.errorCodeName}"
                        exportButton.isEnabled = true
                    }
                }).build()
            exportButton.isEnabled = false
            status.setText(R.string.working)
            transformer.start(Composition.Builder(EditedMediaItemSequence(items)).build(), temp.absolutePath)
        } catch (e: Exception) {
            status.setText(R.string.failed)
            exportButton.isEnabled = true
        }
    }
}

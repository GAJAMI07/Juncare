package com.juncare.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * 잔디밭 위젯 그림(PNG)을 바탕화면 앱에 건네주는 통로.
 * 그림을 직접 보내면 용량 한도에 걸려서, 파일로 저장해 두고 주소만 보냅니다.
 * 위젯 그림 파일 말고는 아무것도 열어주지 않습니다.
 */
class FrameProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val name = uri.lastPathSegment ?: throw FileNotFoundException()
        if (!NAME.matches(name)) throw FileNotFoundException()
        val f = File(File(context!!.cacheDir, DIR), name)
        if (!f.exists()) throw FileNotFoundException()
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "image/png"
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    companion object {
        const val AUTH = "com.juncare.app.frames"
        const val DIR = "garden"
        private val NAME = Regex("^g_[0-9]+_[0-9]+\\.png$")
    }
}

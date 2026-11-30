package com.juncare.app

/**
 * 받침에 따라 조사를 자동으로 붙입니다.
 * 예) 언니가 / 삼촌이, 쭌아 / 몽이야
 * 한글이 아닌 글자로 끝나면 받침이 없는 것으로 처리합니다.
 */
object Josa {
    fun hasBatchim(word: String): Boolean {
        val ch = word.trim().lastOrNull() ?: return false
        if (ch < '가' || ch > '힣') return false
        return (ch - '가') % 28 != 0
    }

    /** 이/가 */
    fun iGa(word: String): String = word + if (hasBatchim(word)) "이" else "가"

    /** 을/를 */
    fun eulReul(word: String): String = word + if (hasBatchim(word)) "을" else "를"

    /** 은/는 */
    fun eunNeun(word: String): String = word + if (hasBatchim(word)) "은" else "는"

    /** 부를 때: 쭌아 / 몽이야 */
    fun call(word: String): String = word + if (hasBatchim(word)) "아" else "야"
}

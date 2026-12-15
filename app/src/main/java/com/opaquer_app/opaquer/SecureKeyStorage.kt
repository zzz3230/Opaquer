package com.opaquer_app.opaquer

class SecureKeyStorage {
    suspend fun save(id: String, data: ByteArray){

    }

    suspend fun load(id: String): ByteArray? {
        return null
    }

    fun delete(id: String) {

    }

    fun contains(id: String): Boolean {
        return false
    }
}
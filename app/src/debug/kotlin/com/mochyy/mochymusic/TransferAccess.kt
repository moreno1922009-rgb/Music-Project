package com.mochyy.mochymusic

import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.importer.transfer.TransferExporter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TransferAccess {
    fun library(): MusicDatabase
    fun exporter(): TransferExporter
}

package com.example.myapplication.domain.model

sealed class DownloadState {
    object Idle : DownloadState()
    data class Downloading(val progress: Float) : DownloadState()
    object Complete : DownloadState()
    data class Error(val message: String) : DownloadState()
}

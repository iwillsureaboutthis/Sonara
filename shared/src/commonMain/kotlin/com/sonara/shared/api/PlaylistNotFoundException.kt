package com.sonara.shared.api

class PlaylistNotFoundException(
    val playlistId: String,
) : Exception()

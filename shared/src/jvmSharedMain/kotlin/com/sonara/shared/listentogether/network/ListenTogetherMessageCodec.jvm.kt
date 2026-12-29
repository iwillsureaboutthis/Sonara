package com.sonara.shared.listentogether.network

import com.sonara.listentogether.codec.MessageCodec

internal actual fun createListenTogetherMessageCodec(): ListenTogetherMessageCodec = MessageCodec()

# Protobuf Lite resolves generated message fields reflectively.
# The generated package is com.metrolist.music.listentogether.proto, set by the
# metroproto schema's java_package option (MessageCodec imports
# com.metrolist.music.listentogether.proto.Listentogether). It is upstream-owned
# and not rebranded to com.sonara, so keep only the package that actually exists.
-keepclassmembers class com.metrolist.music.listentogether.proto.** extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

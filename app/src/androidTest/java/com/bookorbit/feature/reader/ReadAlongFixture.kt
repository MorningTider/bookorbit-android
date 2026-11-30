package com.bookorbit.feature.reader

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun writeReadAlongFixture(file: File) {
    ZipOutputStream(file.outputStream()).use { zip ->
        fun entry(path: String, text: String) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(text.toByteArray())
            zip.closeEntry()
        }
        entry("mimetype", "application/epub+zip")
        entry(
            "META-INF/container.xml",
            """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0"><rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
        )
        entry(
            "book.opf",
            """<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">isolated-readalong</dc:identifier><dc:title>Read Along</dc:title><dc:language>en</dc:language><meta property="media:duration">00:00:08</meta></metadata><manifest><item id="text" href="chapter.xhtml" media-type="application/xhtml+xml" media-overlay="smil"/><item id="smil" href="chapter.smil" media-type="application/smil+xml"/><item id="audio" href="audio.wav" media-type="audio/wav"/></manifest><spine><itemref idref="text"/></spine></package>""",
        )
        entry(
            "chapter.xhtml",
            """<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Read Along</title></head><body><p id="p1">Read along first sentence.</p><p id="p2">Read along second sentence.</p></body></html>""",
        )
        entry(
            "chapter.smil",
            """<smil xmlns="http://www.w3.org/ns/SMIL" version="3.0"><body><seq><par><text src="chapter.xhtml#p1"/><audio src="audio.wav" clipBegin="0s" clipEnd="4s"/></par><par><text src="chapter.xhtml#p2"/><audio src="audio.wav" clipBegin="4s" clipEnd="8s"/></par></seq></body></smil>""",
        )
        val size = 8000 * 8 * 2
        val wav = ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray())
            .putInt(36 + size)
            .put("WAVEfmt ".toByteArray())
            .putInt(16)
            .putShort(1)
            .putShort(1)
            .putInt(8000)
            .putInt(16000)
            .putShort(2)
            .putShort(16)
            .put("data".toByteArray())
            .putInt(size)
        zip.putNextEntry(ZipEntry("audio.wav"))
        zip.write(wav.array())
        zip.closeEntry()
    }
}

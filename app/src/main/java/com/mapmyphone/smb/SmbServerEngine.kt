package com.mapmyphone.smb

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.*
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.ServerSocket
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.*

class SmbServerEngine(
    private val context: Context,
    private val sharedUri: Uri,
    val port: Int = 8080
) {
    private var serverSocket: ServerSocket? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var _isRunning = false

    companion object {
        private const val BUFFER_SIZE = 262144 // 256 KB
    }

    private val gmtFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("GMT")
    }

    fun start() {
        if (_isRunning) return
        val ss = ServerSocket(port).also { it.receiveBufferSize = BUFFER_SIZE }
        serverSocket = ss
        _isRunning = true
        scope.launch {
            while (isActive && !ss.isClosed) {
                try {
                    val socket = ss.accept()
                    launch { handleClient(socket) }
                } catch (e: Exception) {
                    if (!ss.isClosed) e.printStackTrace()
                }
            }
        }
    }

    fun stop() {
        _isRunning = false
        scope.coroutineContext.cancelChildren()
        serverSocket?.close()
        serverSocket = null
    }

    fun isRunning() = _isRunning

    private fun handleClient(socket: java.net.Socket) {
        try {
            socket.use { s ->
                val bis = BufferedInputStream(s.inputStream)
                val out = BufferedOutputStream(s.outputStream)

                val requestLine = readHttpLine(bis) ?: return
                val tokens = requestLine.split(" ")
                if (tokens.size < 2) return

                val method = tokens[0].uppercase()
                val rawPath = tokens[1]
                val path = try { URLDecoder.decode(rawPath, "UTF-8") } catch (e: Exception) { rawPath }

                val headers = mutableMapOf<String, String>()
                var h = readHttpLine(bis)
                while (!h.isNullOrEmpty()) {
                    val i = h.indexOf(':')
                    if (i > 0) headers[h.substring(0, i).lowercase().trim()] = h.substring(i + 1).trim()
                    h = readHttpLine(bis)
                }
                val contentLen = headers["content-length"]?.toLongOrNull() ?: 0L

                when (method) {
                    "OPTIONS" -> {
                        sendHeaders(out, 200, "OK", "text/plain", 0,
                            "Allow" to "OPTIONS, GET, HEAD, PUT, DELETE, PROPFIND, MKCOL, MOVE",
                            "DAV" to "1, 2",
                            "MS-Author-Via" to "DAV")
                        out.flush()
                    }
                    "PROPFIND" -> {
                        if (contentLen > 0) bis.skip(contentLen)
                        val doc = resolvePath(path)
                        if (doc == null || !doc.exists()) {
                            sendHeaders(out, 404, "Not Found", "text/plain", 0)
                        } else {
                            val xml = buildPropfindXml(path, headers["depth"] ?: "1", doc)
                            val bytes = xml.toByteArray(Charsets.UTF_8)
                            sendHeaders(out, 207, "Multi-Status", "application/xml; charset=UTF-8", bytes.size.toLong())
                            out.write(bytes)
                        }
                        out.flush()
                    }
                    "GET" -> {
                        serveFile(path, headOnly = false, out)
                    }
                    "HEAD" -> {
                        serveFile(path, headOnly = true, out)
                    }
                    "PUT" -> {
                        receivePut(path, bis, contentLen)
                        sendHeaders(out, 201, "Created", "text/plain", 0)
                        out.flush()
                    }
                    "DELETE" -> {
                        val ok = performDelete(path)
                        if (ok) sendHeaders(out, 204, "No Content", "text/plain", 0)
                        else sendHeaders(out, 404, "Not Found", "text/plain", 0)
                        out.flush()
                    }
                    "MKCOL" -> {
                        if (contentLen > 0) bis.skip(contentLen)
                        val ok = performMkcol(path)
                        if (ok) sendHeaders(out, 201, "Created", "text/plain", 0)
                        else sendHeaders(out, 409, "Conflict", "text/plain", 0)
                        out.flush()
                    }
                    "MOVE" -> {
                        if (contentLen > 0) bis.skip(contentLen)
                        val ok = performMove(path, headers["destination"] ?: "")
                        if (ok) sendHeaders(out, 201, "Created", "text/plain", 0)
                        else sendHeaders(out, 500, "Internal Server Error", "text/plain", 0)
                        out.flush()
                    }
                    else -> {
                        sendHeaders(out, 405, "Method Not Allowed", "text/plain", 0)
                        out.flush()
                    }
                }
            }
        } catch (e: Exception) {
            // Connection closed or client disconnected
        }
    }

    private fun readHttpLine(bis: BufferedInputStream): String? {
        val sb = StringBuilder()
        var b = bis.read()
        if (b == -1) return null
        while (b != -1 && b.toChar() != '\n') {
            if (b.toChar() != '\r') sb.append(b.toChar())
            b = bis.read()
        }
        return sb.toString()
    }

    private fun sendHeaders(
        out: BufferedOutputStream,
        code: Int,
        message: String,
        contentType: String,
        contentLength: Long,
        vararg extra: Pair<String, String>
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 $code $message\r\n")
        sb.append("Content-Type: $contentType\r\n")
        sb.append("Content-Length: $contentLength\r\n")
        sb.append("Connection: close\r\n")
        for ((k, v) in extra) sb.append("$k: $v\r\n")
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun buildPropfindXml(path: String, depth: String, root: DocumentFile): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        sb.append("<D:multistatus xmlns:D=\"DAV:\">")
        appendDocProp(sb, path, root)
        if (depth != "0" && root.isDirectory) {
            for (child in root.listFiles()) {
                val name = child.name ?: continue
                val childPath = normalizePath(path) + "/" + name
                appendDocProp(sb, childPath, child)
            }
        }
        sb.append("</D:multistatus>")
        return sb.toString()
    }

    private fun normalizePath(path: String): String =
        if (path == "/" || path.isEmpty()) "" else path.trimEnd('/')

    private fun appendDocProp(sb: StringBuilder, path: String, doc: DocumentFile) {
        val href = if (path.isEmpty() || path == "/") "/" else hrefEncode(path)
        val isDir = doc.isDirectory
        val lastMod = gmtFormat.format(Date(doc.lastModified()))
        sb.append("<D:response>")
        sb.append("<D:href>$href</D:href>")
        sb.append("<D:propstat><D:prop>")
        sb.append("<D:displayname>${xmlEscape(doc.name ?: "")}</D:displayname>")
        if (isDir) {
            sb.append("<D:resourcetype><D:collection/></D:resourcetype>")
        } else {
            sb.append("<D:resourcetype/>")
            sb.append("<D:getcontentlength>${doc.length()}</D:getcontentlength>")
            sb.append("<D:getcontenttype>${xmlEscape(doc.type ?: "application/octet-stream")}</D:getcontenttype>")
        }
        sb.append("<D:getlastmodified>$lastMod</D:getlastmodified>")
        sb.append("</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat>")
        sb.append("</D:response>")
    }

    private fun hrefEncode(path: String): String =
        path.split("/").joinToString("/") { seg ->
            seg.replace(" ", "%20").replace("&", "%26").replace("<", "%3C").replace(">", "%3E")
        }

    private fun xmlEscape(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun serveFile(path: String, headOnly: Boolean, out: BufferedOutputStream) {
        val doc = resolvePath(path)
        if (doc == null || !doc.exists()) {
            sendHeaders(out, 404, "Not Found", "text/plain", 0)
            out.flush()
            return
        }
        if (doc.isDirectory) {
            val html = buildHtmlIndex(doc, path).toByteArray(Charsets.UTF_8)
            sendHeaders(out, 200, "OK", "text/html; charset=UTF-8", html.size.toLong())
            if (!headOnly) out.write(html)
            out.flush()
            return
        }
        val mimeType = doc.type ?: "application/octet-stream"
        sendHeaders(out, 200, "OK", mimeType, doc.length())
        if (!headOnly) {
            context.contentResolver.openInputStream(doc.uri)?.buffered(BUFFER_SIZE)?.use { it.copyTo(out, BUFFER_SIZE) }
        }
        out.flush()
    }

    private fun buildHtmlIndex(dir: DocumentFile, path: String): String {
        val sb = StringBuilder("<html><body><h1>${xmlEscape(path)}</h1><ul>")
        dir.listFiles().forEach { f ->
            val name = f.name ?: return@forEach
            sb.append("<li><a href=\"${hrefEncode(name)}\">$name</a></li>")
        }
        sb.append("</ul></body></html>")
        return sb.toString()
    }

    private fun receivePut(path: String, input: BufferedInputStream, contentLength: Long) {
        val parts = path.trimStart('/').split("/").filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        val parentDoc = if (parts.size == 1) DocumentFile.fromTreeUri(context, sharedUri)
                        else resolveDocumentPath(parts.dropLast(1)) ?: return
        val fileName = parts.last()
        val target = parentDoc?.findFile(fileName)
            ?: parentDoc?.createFile("application/octet-stream", fileName) ?: return
        context.contentResolver.openOutputStream(target.uri)?.buffered(BUFFER_SIZE)?.use { out ->
            val buf = ByteArray(BUFFER_SIZE)
            if (contentLength > 0) {
                var remaining = contentLength
                while (remaining > 0) {
                    val read = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                    if (read < 0) break
                    out.write(buf, 0, read)
                    remaining -= read
                }
            } else {
                input.copyTo(out, BUFFER_SIZE)
            }
        }
    }

    private fun performDelete(path: String): Boolean = resolvePath(path)?.delete() ?: false

    private fun performMkcol(path: String): Boolean {
        val parts = path.trimStart('/').split("/").filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        val parent = if (parts.size == 1) DocumentFile.fromTreeUri(context, sharedUri)
                     else resolveDocumentPath(parts.dropLast(1))
        return parent?.createDirectory(parts.last()) != null
    }

    private fun performMove(sourcePath: String, destinationHeader: String): Boolean {
        val source = resolvePath(sourcePath) ?: return false
        val destPath = try { java.net.URL(destinationHeader).path } catch (e: Exception) { destinationHeader }
        val destParts = destPath.trimStart('/').split("/").filter { it.isNotEmpty() }
        val destName = destParts.lastOrNull() ?: return false
        val destParent = if (destParts.size <= 1) DocumentFile.fromTreeUri(context, sharedUri)
                         else resolveDocumentPath(destParts.dropLast(1))
        destParent?.findFile(destName)?.delete()
        return source.renameTo(destName)
    }

    private fun resolvePath(path: String): DocumentFile? {
        val parts = path.trimStart('/').split("/").filter { it.isNotEmpty() }
        return if (parts.isEmpty()) DocumentFile.fromTreeUri(context, sharedUri)
               else resolveDocumentPath(parts)
    }

    private fun resolveDocumentPath(parts: List<String>): DocumentFile? {
        var current = DocumentFile.fromTreeUri(context, sharedUri) ?: return null
        for (part in parts) current = current.findFile(part) ?: return null
        return current
    }
}

package io.github.huang404yan.platypus.core.platform.crypto

/**
 * Windows DPAPI（CryptProtectData / CryptUnprotectData，CurrentUser 范围）。
 *
 * 实现说明：core 没有也不加 jna 依赖（Crypt32Util 在 jna-platform 里，仓库只引了 jna
 * 核心），所以这里全程反射调 jna 的底层 Function 直调 crypt32 —— jna 核心的
 * Memory / Function 足够组 DATA_BLOB 与调用。classpath 上没有 jna 时构造抛
 * ClassNotFoundException，由 KeyProtectorProvider 兜住归为「没有这层保护」。
 * 已在 Windows 本机实测往返成功（deepseek 草稿区 dpapi-probe 探针）。
 */
internal class DpapiProtector : KeyProtector {
    private val memoryCtor: java.lang.reflect.Constructor<*>
    private val writeMethod: java.lang.reflect.Method
    private val setIntMethod: java.lang.reflect.Method
    private val setPointerMethod: java.lang.reflect.Method
    private val getIntMethod: java.lang.reflect.Method
    private val getPointerMethod: java.lang.reflect.Method
    private val getBytesMethod: java.lang.reflect.Method
    private val invokeIntMethod: java.lang.reflect.Method
    private val invokePointerMethod: java.lang.reflect.Method
    private val protectFn: Any
    private val unprotectFn: Any
    private val localFreeFn: Any

    init {
        val functionClass = Class.forName("com.sun.jna.Function")
        val pointerClass = Class.forName("com.sun.jna.Pointer")
        val memoryClass = Class.forName("com.sun.jna.Memory")
        val getFunction = functionClass.getMethod("getFunction", String::class.java, String::class.java)
        memoryCtor = memoryClass.getConstructor(Long::class.javaPrimitiveType)
        writeMethod = pointerClass.getMethod(
            "write", Long::class.javaPrimitiveType, ByteArray::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
        )
        setIntMethod = pointerClass.getMethod("setInt", Long::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        setPointerMethod = pointerClass.getMethod("setPointer", Long::class.javaPrimitiveType, pointerClass)
        getIntMethod = pointerClass.getMethod("getInt", Long::class.javaPrimitiveType)
        getPointerMethod = pointerClass.getMethod("getPointer", Long::class.javaPrimitiveType)
        getBytesMethod = pointerClass.getMethod("getByteArray", Long::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        invokeIntMethod = functionClass.getMethod("invokeInt", Array<Any>::class.java)
        invokePointerMethod = functionClass.getMethod("invokePointer", Array<Any>::class.java)
        protectFn = getFunction.invoke(null, "crypt32", "CryptProtectData")
        unprotectFn = getFunction.invoke(null, "crypt32", "CryptUnprotectData")
        localFreeFn = getFunction.invoke(null, "kernel32", "LocalFree")
    }

    /** DATA_BLOB 内存布局（x64）：{ DWORD cbData; BYTE* pbData; }，共 16 字节。 */
    private fun blob(data: ByteArray): Any {
        val blob = memoryCtor.newInstance(BLOB_BYTES)
        val mem = memoryCtor.newInstance(data.size.toLong())
        writeMethod.invoke(mem, 0L, data, 0, data.size)
        setIntMethod.invoke(blob, 0L, data.size)
        setPointerMethod.invoke(blob, 8L, mem)
        return blob
    }


    private fun freeOut(out: Any) {
        // 输出 blob 的 pbData 由调用方 LocalFree；失败只漏几十字节，不影响正确性。
        runCatching { invokePointerMethod.invoke(localFreeFn, arrayOf<Any?>(getPointerMethod.invoke(out, 8L))) }
    }

    override fun protect(plain: ByteArray): ByteArray? = runCatching {
        val out = memoryCtor.newInstance(BLOB_BYTES)
        val args = arrayOf<Any?>(blob(plain), DESCRIPTION, null, null, null, UI_FORBIDDEN, out)
        if ((invokeIntMethod.invoke(protectFn, args) as Int) == 0) return null
        val size = getIntMethod.invoke(out, 0L) as Int
        val dataPtr = getPointerMethod.invoke(out, 8L) ?: return null
        val bytes = getBytesMethod.invoke(dataPtr, 0L, size) as ByteArray
        freeOut(out)
        bytes
    }.getOrNull()

    override fun unprotect(blob: ByteArray): ByteArray? = runCatching {
        val out = memoryCtor.newInstance(BLOB_BYTES)
        val args = arrayOf<Any?>(blob(blob), null, null, null, null, UI_FORBIDDEN, out)
        if ((invokeIntMethod.invoke(unprotectFn, args) as Int) == 0) return null
        val size = getIntMethod.invoke(out, 0L) as Int
        val dataPtr = getPointerMethod.invoke(out, 8L) ?: return null
        val bytes = getBytesMethod.invoke(dataPtr, 0L, size) as ByteArray
        freeOut(out)
        bytes
    }.getOrNull()

    companion object {
        private const val BLOB_BYTES = 16L
        /** CRYPTPROTECT_UI_FORBIDDEN：保护动作不许弹任何对话框。 */
        private const val UI_FORBIDDEN = 0x1
        /** DPAPI 元数据里的描述串，不含任何敏感内容。 */
        private val DESCRIPTION: Any? = runCatching {
            Class.forName("com.sun.jna.WString")
                .getConstructor(String::class.java)
                .newInstance("Platypus secret key")
        }.getOrNull()
    }
}
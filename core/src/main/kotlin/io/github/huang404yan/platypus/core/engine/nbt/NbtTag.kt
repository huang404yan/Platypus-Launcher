package io.github.huang404yan.platypus.core.engine.nbt

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.GZIPInputStream

/**
 * 一份最小的 NBT 值。
 *
 * 为什么自己写：启动器只碰三个 NBT 文件 —— 存档的 `level.dat`（只读几个字段）、
 * 多人列表的 `servers.dat`（读 + 写）、以及将来可能的 `servers.dat` 备份。
 * 引一个 NBT 库要多带一份依赖进安卓包，而这里需要的东西不到两百行。
 *
 * **写出来的是标准 NBT**：原版自己能读，用户拿别的启动器改过之后我们也能读回来。
 */
sealed interface NbtTag {
    data class Byte(val value: kotlin.Byte) : NbtTag
    data class Short(val value: kotlin.Short) : NbtTag
    data class Int(val value: kotlin.Int) : NbtTag
    data class Long(val value: kotlin.Long) : NbtTag
    data class Float(val value: kotlin.Float) : NbtTag
    data class Double(val value: kotlin.Double) : NbtTag
    data class Text(val value: kotlin.String) : NbtTag
    data class Bytes(val value: kotlin.ByteArray) : NbtTag
    data class Ints(val value: kotlin.IntArray) : NbtTag
    data class Longs(val value: kotlin.LongArray) : NbtTag

    /**
     * 列表。
     *
     * [elementType] 必须留着：NBT 的列表在字节层面要先把元素类型写一遍，
     * 而空列表没有元素可供推断 —— 原版写空列表时用的是 `TAG_End`（0）。
     */
    data class Items(val elementType: kotlin.Byte, val items: kotlin.collections.List<NbtTag>) : NbtTag

    /** 复合标签。用 [LinkedHashMap] 保持写入顺序，读出来的文件与写进去的字节一致。 */
    data class Compound(val entries: kotlin.collections.Map<kotlin.String, NbtTag>) : NbtTag {
        operator fun get(key: kotlin.String): NbtTag? = entries[key]
    }
}

/**
 * NBT 的读写。
 *
 * 两条约定：
 * 1. **读坏了返回 null，不抛异常**。这些文件可能是玩家从网上下的、被半途写坏的、
 *    甚至根本不是 NBT；调用方要能照常把列表画出来（只是显示成空），而不是整页打不开。
 * 2. **长度字段一律挡**。坏文件里读到的长度可能是负的或几百兆，直接 new 数组会 OOM。
 */
object Nbt {

    const val TAG_END: kotlin.Byte = 0
    const val TAG_BYTE: kotlin.Byte = 1
    const val TAG_SHORT: kotlin.Byte = 2
    const val TAG_INT: kotlin.Byte = 3
    const val TAG_LONG: kotlin.Byte = 4
    const val TAG_FLOAT: kotlin.Byte = 5
    const val TAG_DOUBLE: kotlin.Byte = 6
    const val TAG_BYTE_ARRAY: kotlin.Byte = 7
    const val TAG_STRING: kotlin.Byte = 8
    const val TAG_LIST: kotlin.Byte = 9
    const val TAG_COMPOUND: kotlin.Byte = 10
    const val TAG_INT_ARRAY: kotlin.Byte = 11
    const val TAG_LONG_ARRAY: kotlin.Byte = 12

    /** 一个值对应的标签类型。写列表时要用。 */
    fun typeOf(tag: NbtTag): kotlin.Byte = when (tag) {
        is NbtTag.Byte -> TAG_BYTE
        is NbtTag.Short -> TAG_SHORT
        is NbtTag.Int -> TAG_INT
        is NbtTag.Long -> TAG_LONG
        is NbtTag.Float -> TAG_FLOAT
        is NbtTag.Double -> TAG_DOUBLE
        is NbtTag.Text -> TAG_STRING
        is NbtTag.Bytes -> TAG_BYTE_ARRAY
        is NbtTag.Ints -> TAG_INT_ARRAY
        is NbtTag.Longs -> TAG_LONG_ARRAY
        is NbtTag.Items -> TAG_LIST
        is NbtTag.Compound -> TAG_COMPOUND
    }

    /**
     * 读一份根复合标签。
     *
     * 自动认 gzip：`level.dat` 是 gzip 压的，`servers.dat` 是裸的，而两者都有工具会写成另一种。
     * 认一下不费事，认错了代价是整份读不出来。
     *
     * @return 根复合标签的 entries；不是复合根、或者读到一半坏了，都返回 null。
     */
    fun read(
        bytes: kotlin.ByteArray,
        strings: UiStrings = UiStringsZhCn,
    ): kotlin.collections.Map<kotlin.String, NbtTag>? {
        if (bytes.size < 3) return null
        return runCatching {
            val payload = if (bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) {
                GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
            } else {
                bytes
            }
            DataInputStream(ByteArrayInputStream(payload)).use { input ->
                if (input.readUnsignedByte().toByte() != TAG_COMPOUND) return null
                input.readUTF() // 根标签的名字，原版写空串
                readCompound(input, strings)
            }
        }.getOrNull()
    }

    /** 写一份根复合标签。根名字原版写空串，这里跟着写空串。 */
    fun write(root: kotlin.collections.Map<kotlin.String, NbtTag>): kotlin.ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeByte(TAG_COMPOUND.toInt())
            out.writeUTF("")
            writeCompound(out, root)
        }
        return buffer.toByteArray()
    }

    private fun readCompound(
        input: DataInputStream,
        strings: UiStrings,
    ): kotlin.collections.Map<kotlin.String, NbtTag> {
        val map = LinkedHashMap<kotlin.String, NbtTag>()
        while (true) {
            val type = input.readUnsignedByte().toByte()
            if (type == TAG_END) return map
            val name = input.readUTF()
            map[name] = readPayload(input, type, strings)
        }
    }

    private fun readPayload(input: DataInputStream, type: kotlin.Byte, strings: UiStrings): NbtTag = when (type) {
        TAG_BYTE -> NbtTag.Byte(input.readByte())
        TAG_SHORT -> NbtTag.Short(input.readShort())
        TAG_INT -> NbtTag.Int(input.readInt())
        TAG_LONG -> NbtTag.Long(input.readLong())
        TAG_FLOAT -> NbtTag.Float(input.readFloat())
        TAG_DOUBLE -> NbtTag.Double(input.readDouble())
        TAG_BYTE_ARRAY -> {
            val size = readLength(input, strings)
            NbtTag.Bytes(kotlin.ByteArray(size).also { input.readFully(it) })
        }
        TAG_STRING -> NbtTag.Text(input.readUTF())
        TAG_LIST -> {
            val elementType = input.readUnsignedByte().toByte()
            val size = readLength(input, strings)
            val list = ArrayList<NbtTag>(size)
            repeat(size) { list.add(readPayload(input, elementType, strings)) }
            NbtTag.Items(elementType, list)
        }
        TAG_COMPOUND -> NbtTag.Compound(readCompound(input, strings))
        TAG_INT_ARRAY -> {
            val size = readLength(input, strings)
            NbtTag.Ints(kotlin.IntArray(size).also { a -> for (i in 0 until size) a[i] = input.readInt() })
        }
        TAG_LONG_ARRAY -> {
            val size = readLength(input, strings)
            NbtTag.Longs(kotlin.LongArray(size).also { a -> for (i in 0 until size) a[i] = input.readLong() })
        }
        else -> throw IllegalStateException(strings.nbtUnknownTagType(type.toString()))
    }

    private fun writeCompound(out: DataOutputStream, entries: kotlin.collections.Map<kotlin.String, NbtTag>) {
        for ((name, tag) in entries) {
            out.writeByte(typeOf(tag).toInt())
            out.writeUTF(name)
            writePayload(out, tag)
        }
        out.writeByte(TAG_END.toInt())
    }

    private fun writePayload(out: DataOutputStream, tag: NbtTag) {
        when (tag) {
            is NbtTag.Byte -> out.writeByte(tag.value.toInt())
            is NbtTag.Short -> out.writeShort(tag.value.toInt())
            is NbtTag.Int -> out.writeInt(tag.value)
            is NbtTag.Long -> out.writeLong(tag.value)
            is NbtTag.Float -> out.writeFloat(tag.value)
            is NbtTag.Double -> out.writeDouble(tag.value)
            is NbtTag.Text -> out.writeUTF(tag.value)
            is NbtTag.Bytes -> {
                out.writeInt(tag.value.size)
                out.write(tag.value)
            }
            is NbtTag.Ints -> {
                out.writeInt(tag.value.size)
                for (v in tag.value) out.writeInt(v)
            }
            is NbtTag.Longs -> {
                out.writeInt(tag.value.size)
                for (v in tag.value) out.writeLong(v)
            }
            is NbtTag.Items -> {
                out.writeByte(tag.elementType.toInt())
                out.writeInt(tag.items.size)
                for (item in tag.items) writePayload(out, item)
            }
            is NbtTag.Compound -> writeCompound(out, tag.entries)
        }
    }

    /**
     * 长度字段要挡一下：坏文件里读到的长度可能是负的或几百兆，
     * 直接 new 数组会 OOM，而不是老老实实返回 null。
     */
    private fun readLength(input: DataInputStream, strings: UiStrings): Int {
        val size = input.readInt()
        require(size >= 0 && size <= input.available()) { strings.nbtBadLength(size) }
        return size
    }
}

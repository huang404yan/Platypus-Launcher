package io.github.huang404yan.platypus.core.contract

/**
 * 一个游戏目录（实例根，或者共享的 `.minecraft`）。
 *
 * 为什么不是直接传 `java.io.File`：契约层一条铁律是不许出现任何 `java.*`。
 * 更要紧的是语义 —— `File` 既能是目录也能是文件、既能存在也能不存在、既能相对也能绝对，
 * 而一个函数要的其实只有一种。把它包成类型之后，「这里要的是目录」由签名说了算，
 * 不再靠注释和调用方的记性。
 *
 * [path] 存绝对路径。没有校验、没有 IO：这个类型只负责「说得清是什么」，
 * 是不是真的目录、建不建得出来，是 platform 层的事。
 */
@JvmInline
value class GameDir(val path: String)

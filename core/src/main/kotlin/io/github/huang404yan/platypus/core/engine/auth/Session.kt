package io.github.huang404yan.platypus.core.engine.auth

data class Session(
    val username: String,
    val uuid: String,
    val accessToken: String,
    val userType: String = "msa",
)

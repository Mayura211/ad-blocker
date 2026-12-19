package com.adshield.mini

fun ToggleError.messageRes(): Int = when (this) {
    ToggleError.UNSUPPORTED -> R.string.err_unsupported
    ToggleError.NO_PERMISSION -> R.string.err_no_permission
    ToggleError.INVALID_HOSTNAME -> R.string.err_invalid_hostname
    ToggleError.WRITE_REJECTED -> R.string.err_write_rejected
}

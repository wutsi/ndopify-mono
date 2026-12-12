package com.wutsi.ndopify.common.dto

object HttpHeader {
    const val TENANT_ID = "X-Tenant-ID"
    const val TRACE_ID = "X-Trace-ID"
    const val REQUEST_ID = "X-Request-ID"
    const val CLIENT_ID = "X-Client-ID"
    const val DEVICE_ID = "X-Device-ID"
    const val CLIENT_INFO = "X-Client-Info"
    const val FORWARDED_CLIENT_IP = "X-Forwarded-Client-IP"
    const val FORWARDED_CLIENT_IP_SECRET = "X-Forwarded-Client-IP-Secret"
}

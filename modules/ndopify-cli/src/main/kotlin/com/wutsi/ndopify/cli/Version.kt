package com.wutsi.ndopify.cli

/**
 * The CLI's version, read from the packaged jar's manifest.
 *
 * The build writes `${project.version}` into `Implementation-Version`; a test or IDE classpath has no manifest entry
 * and reports `dev`.
 */
object Version {
    /** Returns the manifest's `Implementation-Version`, or `dev` on a classpath run. */
    fun current(): String = Version::class.java.`package`?.implementationVersion ?: "dev"
}

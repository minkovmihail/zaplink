/**
 * Embedded local HTTP server (M1).
 *
 * [EmbeddedServer] owns a single Ktor CIO engine bound to
 * [ServerConfig.DEFAULT] (`0.0.0.0:8080`) and exposes its state
 * as `StateFlow`s, independent of Compose. [ZapLinkModule]
 * installs `GET /` (landing page) and `GET /api/v1/info`
 * (JSON). [NetworkAddressProvider] resolves the LAN IPv4
 * address. No uploads, authentication, discovery or foreground
 * services yet.
 */
package com.zaplink.server

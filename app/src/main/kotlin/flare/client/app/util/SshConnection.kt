package flare.client.app.util

import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.SecurityProfile
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.transport.verification.HostKeyVerifier

internal fun connectSsh(
    host: String,
    port: Int,
    user: String,
    password: String,
    verifier: HostKeyVerifier
): SSHClient {
    try {
        return openSshSession(SSHClient(), host, port, user, password, verifier)
    } catch (_: TransportException) {
        // Retrying with legacy algorithms for older servers that still use ssh-rsa or SHA-1.
    }
    return openSshSession(
        SSHClient(DefaultConfig(SecurityProfile.LEGACY)),
        host,
        port,
        user,
        password,
        verifier
    )
}

private fun openSshSession(
    client: SSHClient,
    host: String,
    port: Int,
    user: String,
    password: String,
    verifier: HostKeyVerifier
): SSHClient {
    try {
        client.addHostKeyVerifier(verifier)
        client.connectTimeout = 10000
        client.timeout = 15000
        client.connect(host, port)
        client.authPassword(user, password)
        return client
    } catch (e: Exception) {
        try {
            client.disconnect()
        } catch (_: Exception) {
        }
        throw e
    }
}

// What the signed-in test's browser talks through: a proxy that takes every https connection to the test network's gateway (stack/), which
// answers as the made-up hosts and the public account directory the site asks. A host it doesn't know is refused, so nothing leaves the machine.
import { createServer } from 'node:http'
import { connect } from 'node:net'

const HOSTS = ['web.at.internal', 'pds.example.test', 'appview.at.internal', 'plc.directory']

/** Starts the proxy to [gateway] (host:port) and returns its address, what it refused and how to stop it. */
export async function startProxy(gateway) {
  const [host, port] = gateway.split(':')
  const refused = new Set()
  const sockets = new Set()
  const server = createServer((_, response) => response.writeHead(502).end())
  server.on('connect', (request, client, head) => {
    const asked = request.url.split(':')[0]
    sockets.add(client)
    client.on('error', () => {}).on('close', () => sockets.delete(client))
    if (!HOSTS.includes(asked)) {
      refused.add(asked)
      client.end('HTTP/1.1 502 Bad Gateway\r\n\r\n')
      return
    }
    const upstream = connect(Number(port), host, () => {
      client.write('HTTP/1.1 200 Connection Established\r\n\r\n')
      upstream.write(head)
      upstream.pipe(client).pipe(upstream)
    })
    upstream.on('error', () => client.destroy())
    client.on('close', () => upstream.destroy())
  })
  await new Promise((started) => server.listen(0, '127.0.0.1', started))
  const stop = () => {
    for (const socket of sockets) socket.destroy()
    return new Promise((stopped) => server.close(stopped))
  }
  return { url: `http://127.0.0.1:${server.address().port}`, refused, stop }
}

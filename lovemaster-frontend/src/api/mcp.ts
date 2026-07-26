import client from './client'

export interface McpStatus {
  serverName: string
  protocol: string
  sseEndpoint: string
  messageEndpoint: string
  tools: { name: string; description: string }[]
}

export async function getMcpStatus(): Promise<McpStatus> {
  const { data } = await client.get('/mcp/status')
  return data
}

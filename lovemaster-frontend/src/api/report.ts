import client from './client'
import type { LoveReport } from '@/types/message'

export async function generateReport(description: string): Promise<LoveReport> {
  const { data } = await client.get('/love/report', { params: { description } })
  return data
}

import client from './client'

export type Provider = 'dashscope' | 'ollama'

export async function sendMessage(provider: Provider, message: string, sessionId: string, signal?: AbortSignal): Promise<string> {
  const { data } = await client.get('/chat', {
    params: { message, sessionId, provider },
    signal
  })
  return data as string
}

export async function sendVisionMessage(message: string, image: File): Promise<string> {
  const form = new FormData()
  form.append('message', message)
  form.append('image', image)
  const { data } = await client.post('/vision', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  return data as string
}

export async function analyzeChatRecord(message: string, image: File, signal?: AbortSignal): Promise<string> {
  const form = new FormData()
  form.append('message', message)
  form.append('image', image)
  const { data } = await client.post('/chat/analyze-record', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
    signal
  })
  return data as string
}

export async function exportPdf(title: string, content: string): Promise<void> {
  const response = await client.post('/pdf/export', { title, content }, {
    responseType: 'blob'
  })
  const blob = response.data as Blob
  const filename = `${title || '恋爱大师报告'}.pdf`

  // 优先使用 File System Access API（弹"另存为"对话框，用户自选路径）
  if ('showSaveFilePicker' in window) {
    try {
      const handle = await (window as any).showSaveFilePicker({
        suggestedName: filename,
        types: [{ description: 'PDF文件', accept: { 'application/pdf': ['.pdf'] } }]
      })
      const writable = await handle.createWritable()
      await writable.write(blob)
      await writable.close()
      return
    } catch (e: any) {
      if (e.name === 'AbortError') return // 用户取消
    }
  }

  // 回退：blob 下载
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}

export async function clearSession(sessionId: string): Promise<void> {
  await client.delete(`/sessions/${sessionId}`)
}

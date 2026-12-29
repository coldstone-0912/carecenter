let token = ''
export function setToken(value) { token = value || '' }
export async function api(path, options = {}) {
  const headers = { ...options.headers }
  if (token) headers.Authorization = 'Bearer ' + token
  if (options.body) headers['Content-Type'] = 'application/json'
  const response = await fetch('/api' + path, { ...options, headers })
  if (response.status === 204) return null
  const data = await response.json().catch(() => ({}))
  if (!response.ok) {
    if (response.status === 401 && path !== '/login') window.dispatchEvent(new Event('session-expired'))
    throw new Error(data.message || '请求失败（' + response.status + '）')
  }
  return data
}
export function post(path, body) {
  return api(path, { method: 'POST', ...(body ? { body: JSON.stringify(body) } : {}) })
}

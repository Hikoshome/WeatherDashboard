import { API_BASE } from './config'

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    method: options.method || 'GET',
    headers: { Accept: 'application/json', ...(options.headers || {}) },
    body: options.body
  })

  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`)
  }

  return response.json()
}

async function safeRequest(path, fallback) {
  try {
    return await request(path)
  } catch {
    return fallback
  }
}

export function fetchCityDashboard(cityId) {
  return request(`/weather/cities/${cityId}/dashboard`)
}

export function triggerCityRefreshNow(cityId) {
  return request(`/weather/cities/${cityId}/refresh-now`, { method: 'POST' })
}

export async function fetchCityDashboardBundle(cityId) {
  try {
    const dashboard = await fetchCityDashboard(cityId)
    const hourlyTrend7d = await safeRequest(`/weather/cities/${cityId}/trends/7d`, [])
    return { ...dashboard, hourlyTrend7d }
  } catch {
    const [currentWeather, indices, warnings, hourlyTrend, hourlyTrend7d, forecastTrend] = await Promise.all([
      safeRequest(`/weather/cities/${cityId}/current`, null),
      safeRequest(`/weather/cities/${cityId}/indices`, []),
      safeRequest(`/weather/cities/${cityId}/warnings`, []),
      safeRequest(`/weather/cities/${cityId}/trends/24h`, []),
      safeRequest(`/weather/cities/${cityId}/trends/7d`, []),
      safeRequest(`/weather/cities/${cityId}/forecast/7d`, [])
    ])

    return {
      cityId,
      cityName: null,
      provinceName: null,
      currentWeather,
      indices,
      warnings,
      hourlyTrend,
      hourlyTrend7d,
      forecastTrend
    }
  }
}

export function fetchProvinceTrend1m(limit = 60) {
  return request(`/weather/province/trends/1m?limit=${encodeURIComponent(limit)}`)
}

export function fetchProvinceDashboard(trendLimit = 60) {
  return request(`/weather/province/dashboard?trendLimit=${encodeURIComponent(trendLimit)}`)
}

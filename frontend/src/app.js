import * as echarts from 'echarts'
import { CITY_OPTIONS, DEFAULT_CITY_ID, DEFAULT_CITY_NAME } from './config'
import { fetchCityDashboardBundle, triggerCityRefreshNow } from './api'
import { getLast3DError, getMapMode, initMap, resizeMap, setMapMode, updateMapCity } from './map'
import './app.css'

const app = document.querySelector('#app')

app.innerHTML = `
  <div class="screen">
    <header class="top-strip neon-frame">
      <div class="top-left">
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>今日气温</span>
            <strong id="headTempRange">--°~--°</strong>
          </div>
          <div id="topTrendChart" class="wx-chip__chart"></div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>当前风速</span>
            <strong id="headWind">-- km/h</strong>
          </div>
          <div id="topWindChart" class="wx-chip__chart"></div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>当前湿度</span>
            <strong id="headHumidity">--%</strong>
          </div>
          <div id="topHumidityChart" class="wx-chip__chart"></div>
        </div>
      </div>
      <div class="top-title">
        <h1 id="screenTitle">大连市气象数据管理大屏</h1>
        <p>实时天气 · 预报趋势 · 预警监测 · 生活指数</p>
      </div>
      <div class="top-right">
        <div class="top-nav">
          <div class="top-controls top-controls-home">
            <button id="homeBtn" class="btn btn-home" type="button">回到主屏</button>
          </div>
          <div class="top-controls">
            <select id="citySelect" class="select"></select>
            <button id="refreshBtn" class="btn" type="button">刷新</button>
          </div>
        </div>
        <div class="clock"><strong id="clockText">--:--:--</strong></div>
      </div>
    </header>

    <main class="coord-stage">
      <section class="panel neon-frame slot left1">
        <h2 class="panel-title">实时指标</h2>
        <div class="panel-body"><div id="metricGrid" class="metric-grid"></div></div>
      </section>

      <section class="panel neon-frame slot left2">
        <h2 class="panel-title">预警列表</h2>
        <div class="panel-body"><div id="warningList" class="warning-list"></div></div>
      </section>

      <section class="panel neon-frame slot left3">
        <h2 class="panel-title">7天天气现象分布（按小时样本）</h2>
        <div class="panel-body"><div id="statusChart" class="chart"></div></div>
      </section>

      <section class="panel neon-frame slot centerMap">
        <div class="title-row">
          <h2 id="mapTitle" class="panel-title">大连市地图</h2>
          <div class="title-row__map-tools">
            <span id="mapFocus">大连 · 城区分布</span>
            <div class="map-mode-switch">
              <button id="mapMode2dBtn" class="btn map-mode-btn is-active" type="button">2D</button>
              <button id="mapMode3dBtn" class="btn map-mode-btn" type="button">3D</button>
            </div>
          </div>
        </div>
        <div class="panel-body map-body"><div id="mapBox" class="map-box"></div></div>
      </section>

      <section class="panel neon-frame slot centerBottom">
        <h2 class="panel-title">历史24小时趋势</h2>
        <div class="panel-body"><div id="trendChart" class="chart"></div></div>
      </section>

      <section class="panel neon-frame slot right1">
        <h2 class="panel-title">实时舒适度雷达图</h2>
        <div class="panel-body"><div id="comfortChart" class="chart"></div></div>
      </section>

      <section class="panel neon-frame slot right2">
        <h2 class="panel-title">生活指数</h2>
        <div class="panel-body"><div id="indexList" class="index-list"></div></div>
      </section>

      <section class="panel neon-frame slot right3">
        <h2 class="panel-title">7天预报</h2>
        <div class="panel-body"><div id="forecastChart" class="chart"></div></div>
      </section>
    </main>

    <div id="warningModal" class="warning-modal is-hidden" aria-hidden="true">
      <div class="warning-modal__mask" data-close-warning-modal></div>
      <section class="warning-modal__panel" role="dialog" aria-modal="true" aria-labelledby="warningModalTitle">
        <header class="warning-modal__head">
          <h3 id="warningModalTitle">预警详情</h3>
          <button id="warningModalClose" class="warning-modal__close" type="button">关闭</button>
        </header>
        <div class="warning-modal__meta">
          <span id="warningModalLevel">--</span>
          <time id="warningModalTime">--</time>
        </div>
        <article id="warningModalText" class="warning-modal__text">--</article>
      </section>
    </div>
    <div id="appToast" class="app-toast is-hidden" role="status" aria-live="polite">刷新成功</div>
  </div>
`

const dom = {
  homeBtn: document.querySelector('#homeBtn'),
  screenTitle: document.querySelector('#screenTitle'),
  mapTitle: document.querySelector('#mapTitle'),
  mapMode2dBtn: document.querySelector('#mapMode2dBtn'),
  mapMode3dBtn: document.querySelector('#mapMode3dBtn'),
  citySelect: document.querySelector('#citySelect'),
  refreshBtn: document.querySelector('#refreshBtn'),
  clockText: document.querySelector('#clockText'),
  mapFocus: document.querySelector('#mapFocus'),
  headTempRange: document.querySelector('#headTempRange'),
  headWind: document.querySelector('#headWind'),
  headHumidity: document.querySelector('#headHumidity'),
  metricGrid: document.querySelector('#metricGrid'),
  warningList: document.querySelector('#warningList'),
  indexList: document.querySelector('#indexList'),
  warningModal: document.querySelector('#warningModal'),
  warningModalClose: document.querySelector('#warningModalClose'),
  warningModalTitle: document.querySelector('#warningModalTitle'),
  warningModalLevel: document.querySelector('#warningModalLevel'),
  warningModalTime: document.querySelector('#warningModalTime'),
  warningModalText: document.querySelector('#warningModalText'),
  appToast: document.querySelector('#appToast')
}

const charts = {
  topTrend: echarts.init(document.querySelector('#topTrendChart')),
  topWind: echarts.init(document.querySelector('#topWindChart')),
  topHumidity: echarts.init(document.querySelector('#topHumidityChart')),
  comfort: echarts.init(document.querySelector('#comfortChart')),
  status: echarts.init(document.querySelector('#statusChart')),
  trend: echarts.init(document.querySelector('#trendChart')),
  forecast: echarts.init(document.querySelector('#forecastChart'))
}

const initialCityIdFromQuery = new URLSearchParams(window.location.search).get('cityId')
const initialCityId = CITY_OPTIONS.some((city) => city.id === initialCityIdFromQuery)
  ? initialCityIdFromQuery
  : DEFAULT_CITY_ID

const defaultCity = CITY_OPTIONS.find((city) => city.id === initialCityId)
const currentCity = {
  id: defaultCity?.id || DEFAULT_CITY_ID,
  name: defaultCity?.name || DEFAULT_CITY_NAME,
  adcode: defaultCity?.adcode || '210200'
}
let warningDetailStore = []
let toastTimer = null
let cityMapMode = '2d'

function safeNum(value) {
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function toLocalDateString(date = new Date()) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function pick7DayForecastFromToday(forecastTrend) {
  const today = toLocalDateString()
  return (forecastTrend || [])
    .filter((item) => item?.fxDate && item.fxDate >= today)
    .sort((a, b) => (a.fxDate || '').localeCompare(b.fxDate || ''))
    .slice(0, 7)
}

function formatTrendAxisLabel(time, withDay = false) {
  if (!time) return '--'
  const raw = String(time).replace('T', ' ')
  if (raw.length < 16) return raw
  return withDay ? raw.slice(5, 16) : raw.slice(11, 16)
}

function fmt(value, suffix = '') {
  return value == null || value === '' ? `--${suffix}` : `${value}${suffix}`
}

function fmtCompactNumber(value, suffix = '') {
  const num = Number(value)
  if (!Number.isFinite(num)) return `--${suffix}`
  const shown = Number.isInteger(num) ? String(num) : num.toFixed(1)
  return `${shown}${suffix}`
}

function buildTempRangeText(minTemp, maxTemp) {
  const min = Number(minTemp)
  const max = Number(maxTemp)
  if (!Number.isFinite(min) || !Number.isFinite(max)) return '--°~--°'
  const minText = Number.isInteger(min) ? String(min) : min.toFixed(1)
  const maxText = Number.isInteger(max) ? String(max) : max.toFixed(1)
  return `${minText}°~${maxText}°`
}

function updateClock() {
  dom.clockText.textContent = new Date().toLocaleString('zh-CN', { hour12: false })
}

function initCitySelect() {
  dom.citySelect.innerHTML = CITY_OPTIONS
    .map((city) => `<option value="${city.id}">${city.name}</option>`)
    .join('')
  dom.citySelect.value = currentCity.id
}

function syncCityQuery(cityId) {
  const url = new URL(window.location.href)
  url.searchParams.set('cityId', cityId)
  window.history.replaceState({}, '', url.toString())
}

function renderMetrics(now) {
  const rows = [
    ['天气状况', now?.text || '--'],
    ['当前温度', fmt(now?.temp, '°C')],
    ['体感温度', fmt(now?.feelsLike, '°C')],
    ['风向', now?.windDir || '--'],
    ['风速', fmt(now?.windSpeed, ' km/h')],
    ['降水', fmt(now?.precip, ' mm')]
  ]

  dom.metricGrid.innerHTML = rows.map((r) => `<div class="metric-card"><span>${r[0]}</span><strong>${r[1]}</strong></div>`).join('')
}

function normalizeWarning(item) {
  return {
    title: item?.title || item?.warningTitle || item?.name || null,
    level: item?.level || item?.severity || item?.severityName || null,
    time: item?.pubTime || item?.issueTime || '--',
    text: item?.text || item?.content || item?.description || null
  }
}

function normalizeCityName(name) {
  return String(name || '')
    .trim()
    .replace(/市|地区|盟|自治州|自治县|县|区/g, '')
}

function detectMentionedCity(text) {
  const content = String(text || '')
  if (!content) return null
  return CITY_OPTIONS.find((city) => {
    const cityName = city?.name || ''
    const cityNorm = normalizeCityName(cityName)
    return (cityName && content.includes(cityName)) || (cityNorm && content.includes(cityNorm))
  }) || null
}

function isWarningDisplayable(warning) {
  if (!warning) return false
  const text = String(warning.text || '').trim()
  const title = String(warning.title || '').trim()
  const level = String(warning.level || '').trim()
  const hasCore = Boolean(title || level)
  if (!hasCore) return false
  if (text && text.startsWith('{') && text.endsWith('}')) return false

  const expected = normalizeCityName(currentCity.name)
  if (!expected) return true
  const combined = `${title} ${text}`
  if (combined.includes(currentCity.name) || combined.includes(expected)) return true

  const mentioned = detectMentionedCity(combined)
  if (!mentioned) return true
  return normalizeCityName(mentioned.name) === expected
}

function levelToneClass(levelText) {
  const level = (levelText || '').trim()
  if (level.includes('红')) return 'is-red'
  if (level.includes('橙')) return 'is-orange'
  if (level.includes('黄')) return 'is-yellow'
  if (level.includes('蓝')) return 'is-blue'
  return 'is-default'
}

function buildRiskItems(now) {
  const wind = safeNum(now?.windSpeed)
  const vis = safeNum(now?.vis)
  const precip = safeNum(now?.precip)
  const pressure = safeNum(now?.pressure)

  return [
    { name: '大风关注', active: wind != null && wind >= 10, desc: `风速 ${fmt(now?.windSpeed, ' km/h')}` },
    { name: '低能见度关注', active: vis != null && vis <= 5, desc: `能见度 ${fmt(now?.vis, ' km')}` },
    { name: '降水关注', active: precip != null && precip >= 0.5, desc: `降水 ${fmt(now?.precip, ' mm')}` },
    { name: '气压波动关注', active: pressure != null && pressure < 1000, desc: `气压 ${fmt(now?.pressure, ' hPa')}` }
  ]
}

function resetWarningDetails() {
  warningDetailStore = []
}

function pushWarningDetail(warning) {
  warningDetailStore.push(warning)
  return warningDetailStore.length - 1
}

function openWarningModalByIndex(indexText) {
  const index = Number(indexText)
  if (!Number.isInteger(index) || index < 0 || index >= warningDetailStore.length) return
  const warning = warningDetailStore[index]
  dom.warningModalTitle.textContent = warning.title || '预警详情'
  dom.warningModalLevel.textContent = warning.level || '--'
  dom.warningModalTime.textContent = warning.time || '--'
  dom.warningModalText.textContent = warning.text || '--'
  dom.warningModal.classList.remove('is-hidden')
  dom.warningModal.setAttribute('aria-hidden', 'false')
}

function closeWarningModal() {
  dom.warningModal.classList.add('is-hidden')
  dom.warningModal.setAttribute('aria-hidden', 'true')
}

function showToast(message, isError = false) {
  if (toastTimer) clearTimeout(toastTimer)
  dom.appToast.textContent = message
  dom.appToast.classList.remove('is-hidden', 'is-error')
  if (isError) dom.appToast.classList.add('is-error')
  toastTimer = setTimeout(() => {
    dom.appToast.classList.add('is-hidden')
  }, 1800)
}

function syncMapModeButtons(mode) {
  const is3d = mode === '3d'
  dom.mapMode2dBtn.classList.toggle('is-active', !is3d)
  dom.mapMode3dBtn.classList.toggle('is-active', is3d)
}

async function applyMapMode(mode) {
  const nextMode = mode === '3d' ? '3d' : '2d'
  if (cityMapMode === nextMode) return
  cityMapMode = nextMode
  syncMapModeButtons(cityMapMode)
  await setMapMode(cityMapMode)
  const actualMode = getMapMode()
  cityMapMode = actualMode
  syncMapModeButtons(cityMapMode)
  if (nextMode === '3d' && actualMode !== '3d') {
    const detail = getLast3DError()
    showToast(`3D地图加载失败，已切回2D${detail ? `：${detail}` : ''}`, true)
  }
}

function renderWarnings(warnings, now) {
  resetWarningDetails()
  const validWarnings = (warnings || [])
    .map((item) => normalizeWarning(item))
    .filter((warning) => isWarningDisplayable(warning))

  if (validWarnings.length) {
    dom.warningList.innerHTML = validWarnings.slice(0, 8).map((warning) => {
      const tone = levelToneClass(warning.level)
      const detailIndex = pushWarningDetail(warning)
      return `
        <article class="warn-card warn-card--active ${tone}">
          <div class="warn-card__top">
            <h3>${warning.title || '天气预警'}</h3>
            <span class="warn-badge">${warning.level || '--'}</span>
          </div>
          <p class="warn-card__text">${warning.text || '--'}</p>
          <div class="warn-card__meta">
            <button class="warn-link" type="button" data-warning-detail="${detailIndex}">查看详情</button>
            <time>${warning.time}</time>
          </div>
        </article>
      `
    }).join('')
    return
  }

  const riskItems = buildRiskItems(now)
  const activeCount = riskItems.filter((item) => item.active).length

  const riskHtml = riskItems
    .map((item) => `
      <li class="risk-item ${item.active ? 'is-active' : ''}">
        <span>${item.name}</span>
        <em>${item.active ? '关注中' : '正常'}</em>
        <small>${item.desc}</small>
      </li>
    `)
    .join('')

  dom.warningList.innerHTML = `
    <section class="guard-card">
      <strong>当前无预警</strong>
      <span>值守状态：${activeCount > 0 ? '重点关注' : '常规值守'}</span>
      <span>观测时间：${now?.obsTime || '--'}</span>
    </section>
    <section class="warn-subpanel">
      <h4>风险关注</h4>
      <ul class="risk-list">${riskHtml}</ul>
    </section>
  `
}

function renderIndices(indices) {
  if (!indices?.length) {
    dom.indexList.innerHTML = '<div class="empty">暂无生活指数</div>'
    return
  }

  dom.indexList.innerHTML = indices.slice(0, 8).map((item) => {
    const name = item.name || item.type || '指数'
    const level = item.level || item.category || '--'
    const text = item.text || '--'
    return `<article class="index-item"><h3>${name}<em>${level}</em></h3><p>${text}</p></article>`
  }).join('')
}

function renderStatusChart(hourlyTrend7d) {
  const counts = new Map()

  const normalizePhenomenon = (text) => {
    const value = (text || '').trim()
    if (!value) return '未知'
    if (value.includes('雨')) return '雨'
    return value
  }

  ;(hourlyTrend7d || []).forEach((item) => {
    const key = normalizePhenomenon(item?.text)
    counts.set(key, (counts.get(key) || 0) + 1)
  })

  const pieData = Array.from(counts.entries())
    .sort((a, b) => b[1] - a[1])
    .slice(0, 8)
    .map(([name, value]) => ({ name, value }))

  if (!pieData.length) {
    pieData.push({ name: '无数据', value: 1 })
  }

  charts.status.setOption({
    color: ['#26f2ff', '#61f5b8', '#ffd86c', '#ff7f97', '#7b8cff', '#6bc6ff', '#9de48b', '#ffb36b'],
    tooltip: { trigger: 'item' },
    title: {
      text: '单位：小时数（近7天）',
      left: 'center',
      bottom: 22,
      textStyle: { color: '#6f98b2', fontSize: 11, fontWeight: 400 }
    },
    legend: { bottom: 0, textStyle: { color: '#84aac2', fontSize: 11 } },
    series: [{
      type: 'pie',
      radius: ['52%', '72%'],
      center: ['50%', '42%'],
      itemStyle: { borderColor: '#041018', borderWidth: 2 },
      label: { color: '#c9e8ff' },
      data: pieData
    }]
  })
}

function scoreByDistance(value, center, scale) {
  if (value == null) return 0
  return Math.max(0, Math.min(100, 100 - Math.abs(value - center) * scale))
}

function scoreLinear(value, best, slope) {
  if (value == null) return 0
  return Math.max(0, Math.min(100, best - value * slope))
}

function renderComfortChart(now) {
  const temp = safeNum(now?.temp)
  const humidity = safeNum(now?.humidity)
  const wind = safeNum(now?.windSpeed)
  const vis = safeNum(now?.vis)
  const pressure = safeNum(now?.pressure)
  const precip = safeNum(now?.precip)

  const values = [
    scoreByDistance(temp, 22, 6),
    scoreByDistance(humidity, 50, 3),
    scoreLinear(wind, 100, 6),
    Math.max(0, Math.min(100, (vis == null ? 0 : vis * 10))),
    scoreByDistance(pressure, 1013, 1.2),
    scoreLinear(precip, 100, 35)
  ]

  charts.comfort.setOption({
    tooltip: {
      trigger: 'item',
      confine: true,
      position(pos, _params, _dom, _rect, size) {
        const margin = 8
        const [x, y] = pos
        const viewW = size?.viewSize?.[0] ?? 0
        const viewH = size?.viewSize?.[1] ?? 0
        const boxW = size?.contentSize?.[0] ?? 0
        const boxH = size?.contentSize?.[1] ?? 0

        let left = x + 12
        let top = y - boxH / 2

        if (left + boxW > viewW - margin) left = viewW - boxW - margin
        if (left < margin) left = margin
        if (top + boxH > viewH - margin) top = viewH - boxH - margin
        if (top < margin) top = margin

        return [left, top]
      },
      formatter: () => [
        `温度: ${fmt(now?.temp, '°C')}`,
        `湿度: ${fmt(now?.humidity, '%')}`,
        `风速: ${fmt(now?.windSpeed, ' km/h')}`,
        `能见度: ${fmt(now?.vis, ' km')}`,
        `气压: ${fmt(now?.pressure, ' hPa')}`,
        `降水: ${fmt(now?.precip, ' mm')}`
      ].join('<br/>')
    },
    radar: {
      center: ['50%', '48%'],
      radius: '58%',
      splitNumber: 5,
      name: { color: '#97c4dd', fontSize: 12 },
      axisLine: { lineStyle: { color: 'rgba(75,150,190,0.5)' } },
      splitLine: { lineStyle: { color: 'rgba(65,121,153,0.35)' } },
      splitArea: { areaStyle: { color: ['rgba(6,34,51,0.22)', 'rgba(6,34,51,0.1)'] } },
      indicator: [
        { name: '温度舒适', max: 100 },
        { name: '湿度舒适', max: 100 },
        { name: '风感舒适', max: 100 },
        { name: '能见度', max: 100 },
        { name: '气压平稳', max: 100 },
        { name: '降水影响', max: 100 }
      ]
    },
    series: [
      {
        type: 'radar',
        symbol: 'circle',
        symbolSize: 4,
        lineStyle: { color: '#30edff', width: 2 },
        itemStyle: { color: '#30edff' },
        areaStyle: { color: 'rgba(48, 237, 255, 0.28)' },
        data: [{ value: values, name: '舒适度评分' }]
      }
    ]
  })
}

function renderTopTrendChart(hourlyTrend) {
  const rows = (hourlyTrend || []).slice(-12)
  const tempData = rows.map((item) => safeNum(item?.temp))
  const windData = rows.map((item) => safeNum(item?.windSpeed))
  const humidityData = rows.map((item) => safeNum(item?.humidity))
  const xData = rows.map((_, i) => i + 1)

  charts.topTrend.setOption({
    animation: false,
    grid: { left: 0, right: 0, top: 2, bottom: 2 },
    xAxis: { type: 'category', data: xData, show: false },
    yAxis: { type: 'value', show: false },
    series: [
      {
        type: 'line',
        data: tempData.some((v) => v != null) ? tempData : [0, 0, 0, 0],
        smooth: true,
        symbol: 'none',
        lineStyle: { color: '#6ef3ff', width: 2 },
        areaStyle: { color: 'rgba(110,243,255,0.18)' }
      }
    ]
  })

  charts.topWind.setOption({
    animation: false,
    grid: { left: 0, right: 0, top: 2, bottom: 2 },
    xAxis: { type: 'category', data: xData, show: false },
    yAxis: { type: 'value', show: false },
    series: [
      {
        type: 'bar',
        data: windData.some((v) => v != null) ? windData : [0, 0, 0, 0],
        barMaxWidth: 5,
        itemStyle: { color: 'rgba(114, 255, 208, 0.72)' }
      }
    ]
  })

  charts.topHumidity.setOption({
    animation: false,
    grid: { left: 0, right: 0, top: 2, bottom: 2 },
    xAxis: { type: 'category', data: xData, show: false },
    yAxis: { type: 'value', max: 100, show: false },
    series: [
      {
        type: 'line',
        data: humidityData.some((v) => v != null) ? humidityData : [0, 0, 0, 0],
        smooth: true,
        symbol: 'none',
        lineStyle: { color: '#8fb5ff', width: 2 },
        areaStyle: { color: 'rgba(143, 181, 255, 0.16)' }
      }
    ]
  })
}

function renderTrendChart(hourlyTrend) {
  const rows = (hourlyTrend || []).slice(-24)
  const daySet = new Set(rows.map((r) => (r.time || '').slice(0, 10)).filter(Boolean))
  const withDay = daySet.size > 1
  const x = rows.map((r) => formatTrendAxisLabel(r.time, withDay))
  const temp = rows.map((r) => safeNum(r.temp))
  const hum = rows.map((r) => safeNum(r.humidity))
  const wind = rows.map((r) => safeNum(r.windSpeed))

  charts.trend.setOption({
    tooltip: { trigger: 'axis' },
    legend: { top: 2, right: 6, textStyle: { color: '#84aac2' } },
    grid: { left: 42, right: 20, top: 30, bottom: 24 },
    xAxis: { type: 'category', data: x, axisLabel: { color: '#7ea1b9' }, axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } } },
    yAxis: [
      { type: 'value', axisLabel: { color: '#7ea1b9' }, splitLine: { lineStyle: { color: 'rgba(59,108,138,.3)' } } },
      { type: 'value', axisLabel: { color: '#7ea1b9' }, splitLine: { show: false } }
    ],
    series: [
      { name: '温度', type: 'line', smooth: true, symbol: 'none', data: temp, lineStyle: { width: 2, color: '#1af7ff' } },
      { name: '湿度', type: 'line', smooth: true, symbol: 'none', data: hum, lineStyle: { width: 2, color: '#52f3b2' } },
      { name: '风速', type: 'bar', yAxisIndex: 1, data: wind, itemStyle: { color: 'rgba(72,173,255,.52)' } }
    ]
  })
}

function renderForecastChart(forecastTrend) {
  const rows = pick7DayForecastFromToday(forecastTrend)
  const x = rows.map((r) => (r.fxDate || '').slice(5) || '--')
  const max = rows.map((r) => safeNum(r.tempMax))
  const min = rows.map((r) => safeNum(r.tempMin))
  const precip = rows.map((r) => safeNum(r.precip))

  charts.forecast.setOption({
    tooltip: { trigger: 'axis' },
    legend: { top: 2, right: 6, textStyle: { color: '#84aac2' } },
    grid: { left: 42, right: 20, top: 30, bottom: 24 },
    xAxis: { type: 'category', data: x, axisLabel: { color: '#7ea1b9' }, axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } } },
    yAxis: [
      { type: 'value', axisLabel: { color: '#7ea1b9' }, splitLine: { lineStyle: { color: 'rgba(59,108,138,.3)' } } },
      { type: 'value', axisLabel: { color: '#7ea1b9' }, splitLine: { show: false } }
    ],
    series: [
      { name: '最高温', type: 'line', smooth: true, data: max, lineStyle: { width: 2, color: '#ffd764' } },
      { name: '最低温', type: 'line', smooth: true, data: min, lineStyle: { width: 2, color: '#1af7ff' } },
      { name: '降水', type: 'bar', yAxisIndex: 1, data: precip, itemStyle: { color: 'rgba(115,135,255,.54)' } }
    ]
  })
}

function renderDashboard(dashboard) {
  const currentWeather = dashboard?.currentWeather
  const now = currentWeather?.payload || null
  const warnings = dashboard?.warnings || []
  const indices = dashboard?.indices || []
  const hourlyTrend = dashboard?.hourlyTrend || []
  const hourlyTrend7d = dashboard?.hourlyTrend7d || hourlyTrend
  const forecastTrend = dashboard?.forecastTrend || []
  const forecast7FromToday = pick7DayForecastFromToday(forecastTrend)
  const cityName = dashboard?.cityName || currentWeather?.cityName || currentCity.name
  const today = toLocalDateString()
  const todayForecast = forecast7FromToday.find((item) => item?.fxDate === today) || forecast7FromToday[0] || null

  currentCity.name = cityName
  dom.screenTitle.textContent = `${cityName}市气象数据管理大屏`
  dom.mapTitle.textContent = `${cityName}市地图`
  dom.mapFocus.textContent = `${cityName} · 城区分布`
  dom.headTempRange.textContent = buildTempRangeText(todayForecast?.tempMin, todayForecast?.tempMax)
  dom.headWind.textContent = fmtCompactNumber(now?.windSpeed, ' km/h')
  dom.headHumidity.textContent = fmtCompactNumber(now?.humidity, '%')

  renderMetrics(now)
  renderTopTrendChart(hourlyTrend)
  renderComfortChart(now)
  renderWarnings(warnings, now)
  renderIndices(indices)
  renderStatusChart(hourlyTrend7d)
  renderTrendChart(hourlyTrend)
  renderForecastChart(forecast7FromToday)
}

async function loadData() {
  const dashboard = await fetchCityDashboardBundle(currentCity.id)
  renderDashboard(dashboard)
}

function bindEvents() {
  dom.homeBtn.addEventListener('click', () => {
    window.location.href = '/index.html'
  })

  dom.refreshBtn.addEventListener('click', async () => {
    const originText = dom.refreshBtn.textContent
    dom.refreshBtn.disabled = true
    dom.refreshBtn.textContent = '刷新中'
    try {
      const result = await triggerCityRefreshNow(currentCity.id)
      await loadData()
      showToast(result?.message || '刷新成功')
    } catch (error) {
      dom.warningList.innerHTML = `<div class="empty">数据加载失败：${error.message}</div>`
      showToast('刷新失败', true)
    } finally {
      dom.refreshBtn.disabled = false
      dom.refreshBtn.textContent = originText
    }
  })

  dom.citySelect.addEventListener('change', () => {
    const nextId = dom.citySelect.value
    const nextCity = CITY_OPTIONS.find((city) => city.id === nextId)
    currentCity.id = nextId
    syncCityQuery(nextId)
    currentCity.name = nextCity?.name || currentCity.name
    currentCity.adcode = nextCity?.adcode || currentCity.adcode
    dom.screenTitle.textContent = `${currentCity.name}市气象数据管理大屏`
    dom.mapTitle.textContent = `${currentCity.name}市地图`
    dom.mapFocus.textContent = `${currentCity.name} · 城区分布`
    updateMapCity(currentCity.id, currentCity.name, currentCity.adcode).catch(() => {
      showToast('地图切换失败', true)
    })
    loadData().catch((error) => {
      dom.warningList.innerHTML = `<div class="empty">数据加载失败：${error.message}</div>`
    })
  })

  dom.mapMode2dBtn.addEventListener('click', () => {
    applyMapMode('2d').catch(() => {
      showToast('2D地图加载失败', true)
    })
  })

  dom.mapMode3dBtn.addEventListener('click', () => {
    applyMapMode('3d').catch(() => {
      showToast('3D地图加载失败', true)
    })
  })

  dom.warningList.addEventListener('click', (event) => {
    const target = event.target.closest('[data-warning-detail]')
    if (!target) return
    openWarningModalByIndex(target.getAttribute('data-warning-detail'))
  })

  dom.warningModal.addEventListener('click', (event) => {
    if (event.target.closest('[data-close-warning-modal]')) {
      closeWarningModal()
    }
  })

  dom.warningModalClose.addEventListener('click', closeWarningModal)

  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') closeWarningModal()
  })

  window.addEventListener('resize', () => {
    charts.topTrend.resize()
    charts.topWind.resize()
    charts.topHumidity.resize()
    charts.comfort.resize()
    charts.status.resize()
    charts.trend.resize()
    charts.forecast.resize()
    resizeMap()
  })
}

function boot() {
  initCitySelect()
  syncCityQuery(currentCity.id)
  updateClock()
  bindEvents()

  syncMapModeButtons(cityMapMode)
  initMap(document.querySelector('#mapBox'), {
    cityId: currentCity.id,
    cityName: currentCity.name,
    adcode: currentCity.adcode,
    mode: cityMapMode,
    onSelect(name) {
      dom.mapFocus.textContent = `${currentCity.name} · ${name}`
    }
  }).then(() => {
    cityMapMode = getMapMode()
    syncMapModeButtons(cityMapMode)
  }).catch(() => {
    showToast('地图初始化失败', true)
  })

  loadData().catch((error) => {
    dom.warningList.innerHTML = `<div class="empty">数据加载失败：${error.message}</div>`
  })

  setInterval(updateClock, 1000)
  setInterval(() => {
    loadData().catch(() => {})
  }, 5 * 60 * 1000)
}

boot()

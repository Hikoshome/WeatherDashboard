import './app.css'
import './province.css'
import * as echarts from 'echarts'
import { initMap, resizeMap } from './map'
import { CITY_OPTIONS, DEFAULT_CITY_ID } from './config'
import { fetchProvinceDashboard } from './api'

const app = document.querySelector('#app')
const provinceCityCount = CITY_OPTIONS.length
const provinceCityListHtml = CITY_OPTIONS.map((city) => `<span>${city.name}</span>`).join('')

app.innerHTML = `
  <div class="screen province-screen">
    <header class="top-strip neon-frame">
      <div class="top-left">
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省最低温</span>
            <strong id="headMinTemp">--°C</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">▽</div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省最高温</span>
            <strong id="headMaxTemp">--°C</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">△</div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省平均风速</span>
            <strong id="headAvgWind">-- km/h</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">≈</div>
        </div>
      </div>
      <div class="top-title">
        <h1>辽宁省气象数据管理大屏</h1>
        <p>省级总览 · 城市排行 · 预警监控</p>
      </div>
      <div class="top-right">
        <div class="top-nav province-nav">
          <div class="top-controls province-controls province-city-total" role="group" aria-label="辽宁省14个地市">
            <button id="provinceCityToggleBtn" class="btn province-city-total__btn" type="button" aria-expanded="false" aria-controls="provinceCityPopover">共${provinceCityCount}市</button>
            <div id="provinceCityPopover" class="province-city-total__popover is-hidden">
              <div class="province-city-total__title">辽宁省地市</div>
              <div class="province-city-total__list">${provinceCityListHtml}</div>
            </div>
          </div>
        </div>
        <div class="clock"><strong id="clockText">--:--:--</strong></div>
      </div>
    </header>

    <main class="coord-stage">
      <section class="panel neon-frame slot p-left-big-1">
        <h2 class="panel-title">全省地图总览</h2>
        <div class="panel-body map-body">
          <div id="provinceMapBox" class="map-box"></div>
        </div>
      </section>

      <section class="panel neon-frame slot p-left-big-2">
        <h2 class="panel-title">全省趋势分析</h2>
        <div class="panel-body">
          <div id="provinceTrendChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot p-center-small-1">
        <h2 class="panel-title">全省预警清单</h2>
        <div class="panel-body">
          <div class="province-warning-table">
            <div class="province-warning-head">
              <span>预警简讯</span>
              <span>时间</span>
            </div>
            <div id="provinceWarningScroll" class="province-warning-scroll">
              <div id="provinceWarningList" class="province-warning-list"></div>
            </div>
          </div>
        </div>
      </section>

      <section class="panel neon-frame slot p-center-small-2">
        <h2 class="panel-title">天气现象分布（城市）</h2>
        <div class="panel-body">
          <div id="weatherDistChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot p-center-small-3">
        <h2 class="panel-title">城市温湿风散点图</h2>
        <div class="panel-body">
          <div id="rankLowTempChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot right1">
        <h2 class="panel-title">预警等级分布（玫瑰图）</h2>
        <div class="panel-body">
          <div id="rankHighTempChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot right2">
        <h2 class="panel-title">城市极值卡片</h2>
        <div class="panel-body">
          <div id="provinceExtremeCards" class="province-extreme-cards"></div>
        </div>
      </section>

      <section class="panel neon-frame slot right3">
        <h2 class="panel-title">14市风险热力矩阵</h2>
        <div class="panel-body">
          <div id="rankWindChart" class="chart"></div>
        </div>
      </section>
    </main>
  </div>
`

const dom = {
  clockText: document.querySelector('#clockText'),
  provinceCityToggleBtn: document.querySelector('#provinceCityToggleBtn'),
  provinceCityPopover: document.querySelector('#provinceCityPopover'),
  headMinTemp: document.querySelector('#headMinTemp'),
  headMaxTemp: document.querySelector('#headMaxTemp'),
  headAvgWind: document.querySelector('#headAvgWind'),
  provinceMapBox: document.querySelector('#provinceMapBox'),
  provinceWarningScroll: document.querySelector('#provinceWarningScroll'),
  provinceWarningList: document.querySelector('#provinceWarningList'),
  provinceExtremeCards: document.querySelector('#provinceExtremeCards')
}

const charts = {
  trend: echarts.init(document.querySelector('#provinceTrendChart')),
  weatherDist: echarts.init(document.querySelector('#weatherDistChart')),
  rankLowTemp: echarts.init(document.querySelector('#rankLowTempChart')),
  rankHighTemp: echarts.init(document.querySelector('#rankHighTempChart')),
  rankWind: echarts.init(document.querySelector('#rankWindChart'))
}

let warningScrollTimer = null

function normalizeCityName(name = '') {
  return String(name).trim().replace(/市|地区|盟|自治州|自治县|县|区/g, '')
}

function findCityByMapName(mapName) {
  const normalized = normalizeCityName(mapName)
  if (!normalized) return null
  return CITY_OPTIONS.find((city) => {
    const cityName = normalizeCityName(city.name)
    return cityName === normalized || cityName.includes(normalized) || normalized.includes(cityName)
  }) || null
}

function updateClock() {
  dom.clockText.textContent = new Date().toLocaleString('zh-CN', { hour12: false })
}

function toNum(value) {
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function fmt(value, suffix = '') {
  const num = Number(value)
  if (!Number.isFinite(num)) return `--${suffix}`
  return `${Number.isInteger(num) ? num : num.toFixed(1)}${suffix}`
}

function formatTimeLabel(ts) {
  if (!ts) return '--:--'
  const date = new Date(Number(ts))
  if (Number.isNaN(date.getTime())) return '--:--'
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

function formatDateTime(ts) {
  const date = new Date(Number(ts))
  if (Number.isNaN(date.getTime())) return '--'
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  const hh = String(date.getHours()).padStart(2, '0')
  const mm = String(date.getMinutes()).padStart(2, '0')
  return `${y}-${m}-${d} ${hh}:${mm}`
}

function compactWarningText(item = {}) {
  const city = item.cityName || '--'
  const level = item.warningLevel || ''
  const codeText = String(item.warningCode || '').trim()
  const safeCode = /^\d+$/.test(codeText) ? '' : codeText
  const rawTitle = item.warningTitle || safeCode || '天气预警'
  const kind = rawTitle
    .replace(/.*?(发布|解除)/, '')
    .replace(/预警信号?/g, '预警')
    .replace(/\s+/g, '')
  return `${city} ${level}${kind || '天气预警'}`.trim()
}

function stopWarningScroll() {
  if (warningScrollTimer) {
    clearInterval(warningScrollTimer)
    warningScrollTimer = null
  }
}

function startWarningScroll() {
  stopWarningScroll()
  const half = Math.floor(dom.provinceWarningList.scrollHeight / 2)
  if (!half || half <= dom.provinceWarningScroll.clientHeight) return

  warningScrollTimer = setInterval(() => {
    if (!dom.provinceWarningScroll.matches(':hover')) {
      dom.provinceWarningScroll.scrollTop += 1
      if (dom.provinceWarningScroll.scrollTop >= half) {
        dom.provinceWarningScroll.scrollTop = 0
      }
    }
  }, 42)
}

function renderProvinceWarnings(warnings = [], generatedAt = Date.now()) {
  if (!warnings.length) {
    dom.provinceWarningList.innerHTML = `
      <div class="province-warning-row is-empty">
        <span>当前全省无预警</span>
        <span>${formatDateTime(generatedAt)}</span>
      </div>
    `
    dom.provinceWarningScroll.scrollTop = 0
    stopWarningScroll()
    return
  }

  const rows = warnings.slice(0, 24).map((item) => {
    const text = compactWarningText(item)
    return `
      <div class="province-warning-row">
        <span title="${text}">${text}</span>
        <span>${formatDateTime(generatedAt)}</span>
      </div>
    `
  }).join('')

  dom.provinceWarningList.innerHTML = `${rows}${rows}`
  dom.provinceWarningScroll.scrollTop = 0
  startWarningScroll()
}

function renderTrend(points = []) {
  const rows = Array.isArray(points) ? points : []
  const x = rows.map((item) => formatTimeLabel(item.pointTime))
  const temp = rows.map((item) => toNum(item.avgTemp))
  const humidity = rows.map((item) => toNum(item.avgHumidity))
  const wind = rows.map((item) => toNum(item.avgWindSpeed))
  const precip = rows.map((item) => toNum(item.totalPrecip))

  charts.trend.setOption({
    tooltip: { trigger: 'axis' },
    legend: { top: 2, right: 8, textStyle: { color: '#84aac2', fontSize: 12 } },
    grid: { left: 42, right: 22, top: 30, bottom: 26 },
    xAxis: { type: 'category', data: x, axisLabel: { color: '#7ea1b9' }, axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } } },
    yAxis: [
      { type: 'value', name: '温/湿', axisLabel: { color: '#7ea1b9' }, splitLine: { lineStyle: { color: 'rgba(59,108,138,.3)' } } },
      { type: 'value', name: '风/降', axisLabel: { color: '#7ea1b9' }, splitLine: { show: false } }
    ],
    series: [
      { name: '温度', type: 'line', smooth: true, symbol: 'none', data: temp, lineStyle: { width: 2, color: '#1af7ff' } },
      { name: '湿度', type: 'line', smooth: true, symbol: 'none', data: humidity, lineStyle: { width: 2, color: '#52f3b2' } },
      { name: '风速', type: 'line', yAxisIndex: 1, smooth: true, symbol: 'none', data: wind, lineStyle: { width: 2, color: '#ffd764' } },
      { name: '降水', type: 'bar', yAxisIndex: 1, data: precip, barMaxWidth: 12, itemStyle: { color: 'rgba(115,135,255,.54)' } }
    ]
  }, true)
}

function renderWeatherDistribution(items = []) {
  const data = (items || []).map((item) => ({ name: item.name || '未知', value: toNum(item.count) || 0 }))
  if (!data.length) data.push({ name: '无数据', value: 1 })

  charts.weatherDist.setOption({
    color: ['#29efff', '#61f5b8', '#ffd86c', '#ff7f97', '#7b8cff', '#6bc6ff', '#9de48b', '#ffb36b'],
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { color: '#84aac2', fontSize: 11 } },
    series: [{
      type: 'pie',
      radius: ['46%', '68%'],
      center: ['50%', '43%'],
      itemStyle: { borderColor: '#041018', borderWidth: 2 },
      label: { color: '#c9e8ff', fontSize: 11 },
      data
    }]
  }, true)
}

function warningRoseOption(dashboard) {
  const rows = dashboard?.warningLevelDistribution || []
  const activeCityCount = toNum(dashboard?.summary?.activeCityCount) || 0
  const warningCityCount = toNum(dashboard?.summary?.warningCityCount) || 0
  const noWarningCount = Math.max(0, activeCityCount - warningCityCount)

  const source = rows
    .map((item) => ({ name: item.name || '未知', value: toNum(item.count) || 0 }))
    .filter((item) => item.value > 0)

  if (noWarningCount > 0) {
    source.push({ name: '无预警', value: noWarningCount })
  }

  const data = source.length ? source : [{ name: '无预警', value: 1 }]

  return {
    color: ['#4ecbff', '#ffd36d', '#ff9e64', '#ff6f8e', '#88e8c4', '#8fa9ff'],
    tooltip: {
      trigger: 'item',
      formatter: ({ name, value, percent }) => `${name}<br/>数量：${value}<br/>占比：${percent || 0}%`
    },
    legend: { bottom: 0, textStyle: { color: '#84aac2', fontSize: 11 } },
    series: [{
      type: 'pie',
      roseType: 'radius',
      radius: ['18%', '68%'],
      center: ['50%', '42%'],
      itemStyle: { borderColor: '#041018', borderWidth: 1.5 },
      label: { color: '#d2edff', fontSize: 11 },
      data
    }]
  }
}

function cityScatterOption(cityMetrics = []) {
  const points = cityMetrics
    .map((item) => ({
      name: item.cityName || '--',
      temp: toNum(item.temp),
      humidity: toNum(item.humidity),
      wind: toNum(item.windSpeed)
    }))
    .filter((item) => item.temp != null && item.humidity != null)

  const data = points.map((item) => ({
    name: item.name,
    value: [item.temp, item.humidity, item.wind != null ? item.wind : 0]
  }))

  return {
    tooltip: {
      trigger: 'item',
      formatter: ({ data: point }) => {
        const wind = toNum(point?.value?.[2])
        return `${point?.name || '--'}<br/>温度：${fmt(point?.value?.[0], '°C')}<br/>湿度：${fmt(point?.value?.[1], '%')}<br/>风速：${fmt(wind, ' km/h')}`
      }
    },
    grid: { left: 36, right: 10, top: 20, bottom: 58 },
    xAxis: {
      type: 'value',
      name: '温度',
      nameTextStyle: { color: '#7ea1b9', fontSize: 10 },
      axisLabel: { color: '#7ea1b9' },
      axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } },
      splitLine: { lineStyle: { color: 'rgba(59,108,138,.22)' } }
    },
    yAxis: {
      type: 'value',
      name: '湿度',
      nameTextStyle: { color: '#7ea1b9', fontSize: 10 },
      axisLabel: { color: '#7ea1b9' },
      axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } },
      splitLine: { lineStyle: { color: 'rgba(59,108,138,.22)' } }
    },
    visualMap: {
      show: false,
      min: 0,
      max: 40,
      dimension: 2,
      inRange: { color: ['#52f3b2', '#ffd764', '#ff7b97'] }
    },
    dataZoom: [
      {
        type: 'inside',
        xAxisIndex: 0,
        filterMode: 'none',
        zoomOnMouseWheel: true,
        moveOnMouseMove: true,
        moveOnMouseWheel: true
      },
      {
        type: 'inside',
        yAxisIndex: 0,
        filterMode: 'none',
        zoomOnMouseWheel: true,
        moveOnMouseMove: true,
        moveOnMouseWheel: true
      },
      {
        type: 'slider',
        xAxisIndex: 0,
        filterMode: 'none',
        height: 10,
        bottom: 8,
        borderColor: 'rgba(86,167,204,0.45)',
        fillerColor: 'rgba(59,183,227,0.2)',
        backgroundColor: 'rgba(5,29,43,0.6)',
        handleSize: '70%',
        handleStyle: { color: '#62dfff', borderColor: '#1c708a' },
        textStyle: { color: '#6e9fb9', fontSize: 10 }
      },
      {
        type: 'slider',
        yAxisIndex: 0,
        filterMode: 'none',
        width: 10,
        right: 0,
        borderColor: 'rgba(86,167,204,0.45)',
        fillerColor: 'rgba(59,183,227,0.2)',
        backgroundColor: 'rgba(5,29,43,0.6)',
        handleSize: '70%',
        handleStyle: { color: '#62dfff', borderColor: '#1c708a' },
        textStyle: { color: '#6e9fb9', fontSize: 10 }
      }
    ],
    series: [{
      type: 'scatter',
      data: data.length ? data : [{ name: '无数据', value: [0, 0, 0] }],
      symbolSize: (value) => {
        const wind = toNum(value?.[2]) || 0
        return Math.max(10, Math.min(30, 10 + wind * 0.6))
      },
      itemStyle: { shadowBlur: 10, shadowColor: 'rgba(26,247,255,0.2)' },
      label: {
        show: true,
        formatter: (params) => params?.data?.name || '',
        color: '#9ad9f4',
        fontSize: 10,
        position: 'top'
      }
    }]
  }
}

function riskHeatmapOption(dashboard) {
  const cityMetrics = (dashboard?.cityMetrics || []).map((item) => ({
    cityName: item.cityName || '--',
    temp: toNum(item.temp),
    humidity: toNum(item.humidity),
    wind: toNum(item.windSpeed)
  }))
  const warningSet = new Set((dashboard?.warnings || []).map((item) => normalizeCityName(item.cityName || '')))
  const metricMap = new Map(cityMetrics.map((item) => [normalizeCityName(item.cityName), item]))
  const provinceWarningCount = toNum(dashboard?.summary?.warningCityCount) || 0

  const calcRiskScore = (metric, hasWarning) => {
    if (!metric) return 0
    const tempRisk = metric.temp == null ? 0 : Math.min(25, Math.abs(metric.temp - 22) * 2.5)
    const humidityRisk = metric.humidity == null ? 0 : Math.min(25, Math.abs(metric.humidity - 55) * 0.7)
    const windRisk = metric.wind == null ? 0 : Math.min(35, metric.wind * 1.2)
    const warningRisk = hasWarning ? 30 : 0
    const provinceRisk = provinceWarningCount > 0 ? 5 : 0
    return Math.max(0, Math.min(100, Math.round(tempRisk + humidityRisk + windRisk + warningRisk + provinceRisk)))
  }

  const data = CITY_OPTIONS.map((city, idx) => {
    const x = idx % 7
    const y = Math.floor(idx / 7)
    const key = normalizeCityName(city.name)
    const metric = metricMap.get(key)
    const hasWarning = warningSet.has(key)
    const score = calcRiskScore(metric, hasWarning)
    return [
      x,
      y,
      score,
      city.name,
      metric?.temp,
      metric?.humidity,
      metric?.wind,
      hasWarning ? 1 : 0
    ]
  })

  return {
    title: {
      text: '分值0-100：温湿偏离 + 风速 + 预警加权',
      left: 6,
      top: 2,
      textStyle: { color: '#7ea8c1', fontSize: 10, fontWeight: 400 }
    },
    tooltip: {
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
      formatter: ({ data: item }) => {
        const city = item?.[3] || '--'
        const temp = item?.[4]
        const humidity = item?.[5]
        const wind = item?.[6]
        const warned = item?.[7] ? '是' : '否'
        return `${city}<br/>风险分：${item?.[2] ?? 0}<br/>温度：${fmt(temp, '°C')}<br/>湿度：${fmt(humidity, '%')}<br/>风速：${fmt(wind, ' km/h')}<br/>当前预警：${warned}`
      }
    },
    grid: { left: 8, right: 8, top: 22, bottom: 10, containLabel: false },
    xAxis: { type: 'category', data: ['1', '2', '3', '4', '5', '6', '7'], show: false },
    yAxis: { type: 'category', data: ['第一行', '第二行'], show: false },
    visualMap: {
      show: false,
      min: 0,
      max: 100,
      inRange: { color: ['#2bbcff', '#56ddb1', '#ffd86d', '#ffa56b', '#ff6f8e'] }
    },
    series: [{
      type: 'heatmap',
      data,
      label: {
        show: true,
        formatter: (params) => `${params.data[3]}\n${params.data[2]}`,
        color: '#d9f3ff',
        fontSize: 10,
        lineHeight: 12
      },
      itemStyle: {
        borderColor: 'rgba(10, 54, 80, 0.85)',
        borderWidth: 1,
        shadowBlur: 4,
        shadowColor: 'rgba(0,0,0,0.2)'
      },
      emphasis: {
        itemStyle: { borderColor: '#9ceeff', borderWidth: 1.5 }
      }
    }]
  }
}

function pickExtremeCity(rows = [], field, compare = 'max') {
  const valid = rows
    .map((item) => ({
      city: item.cityName || '--',
      value: toNum(item[field])
    }))
    .filter((item) => item.value != null)
  if (!valid.length) return null
  return valid.reduce((best, item) => {
    if (!best) return item
    if (compare === 'min') return item.value < best.value ? item : best
    return item.value > best.value ? item : best
  }, null)
}

function renderExtremeCards(dashboard) {
  const rows = dashboard?.cityMetrics || []
  const maxTemp = pickExtremeCity(rows, 'temp', 'max')
  const minTemp = pickExtremeCity(rows, 'temp', 'min')
  const maxHumidity = pickExtremeCity(rows, 'humidity', 'max')
  const maxWind = pickExtremeCity(rows, 'windSpeed', 'max')

  const cards = [
    { title: '最高温度城市', city: maxTemp?.city, value: fmt(maxTemp?.value, '°C') },
    { title: '最低温度城市', city: minTemp?.city, value: fmt(minTemp?.value, '°C') },
    { title: '湿度最高城市', city: maxHumidity?.city, value: fmt(maxHumidity?.value, '%') },
    { title: '风速最大城市', city: maxWind?.city, value: fmt(maxWind?.value, ' km/h') }
  ]

  dom.provinceExtremeCards.innerHTML = cards.map((card) => `
    <article class="province-extreme-card">
      <span class="province-extreme-card__title">${card.title}</span>
      <strong class="province-extreme-card__city">${card.city || '--'}</strong>
      <em class="province-extreme-card__value">${card.value}</em>
    </article>
  `).join('')
}

function renderRankings(dashboard) {
  charts.rankLowTemp.setOption(cityScatterOption(dashboard?.cityMetrics || []), true)
  charts.rankHighTemp.setOption(warningRoseOption(dashboard), true)
  renderExtremeCards(dashboard)
  charts.rankWind.setOption(riskHeatmapOption(dashboard), true)
}

function renderTopCards(dashboard) {
  const summary = dashboard?.summary || {}
  dom.headMinTemp.textContent = fmt(summary.minTemp, '°C')
  dom.headMaxTemp.textContent = fmt(summary.maxTemp, '°C')
  dom.headAvgWind.textContent = fmt(summary.avgWindSpeed, ' km/h')
}

function renderDashboard(dashboard) {
  renderTopCards(dashboard)
  renderTrend(dashboard?.trend1m || [])
  renderProvinceWarnings(dashboard?.warnings || [], dashboard?.generatedAt || Date.now())
  renderWeatherDistribution(dashboard?.weatherDistribution || [])
  renderRankings(dashboard)
}

function renderEmptyDashboard() {
  renderDashboard({
    summary: {},
    trend1m: [],
    warnings: [],
    weatherDistribution: [],
    cityMetrics: [],
    topTempCities: [],
    topHumidityCities: [],
    topWindCities: []
  })
}

function setProvinceCityPopoverOpen(open) {
  dom.provinceCityToggleBtn.setAttribute('aria-expanded', open ? 'true' : 'false')
  dom.provinceCityPopover.classList.toggle('is-hidden', !open)
}

dom.provinceCityToggleBtn.addEventListener('click', (event) => {
  event.stopPropagation()
  const open = dom.provinceCityToggleBtn.getAttribute('aria-expanded') === 'true'
  setProvinceCityPopoverOpen(!open)
})

document.addEventListener('click', (event) => {
  if (!event.target.closest('.province-city-total')) {
    setProvinceCityPopoverOpen(false)
  }
})

document.addEventListener('keydown', (event) => {
  if (event.key === 'Escape') {
    setProvinceCityPopoverOpen(false)
  }
})

async function loadProvinceDashboard() {
  try {
    const dashboard = await fetchProvinceDashboard(180)
    renderDashboard(dashboard)
  } catch {
    renderEmptyDashboard()
  }
}

initMap(dom.provinceMapBox, {
  cityId: 'liaoning',
  cityName: '辽宁省',
  adcode: '210000',
  onSelect(mapName) {
    const targetCity = findCityByMapName(mapName)
    const cityId = targetCity?.id || DEFAULT_CITY_ID
    window.location.href = `/city.html?cityId=${encodeURIComponent(cityId)}`
  }
})

window.addEventListener('resize', () => {
  resizeMap()
  charts.trend.resize()
  charts.weatherDist.resize()
  charts.rankLowTemp.resize()
  charts.rankHighTemp.resize()
  charts.rankWind.resize()
})

updateClock()
loadProvinceDashboard()
setInterval(updateClock, 1000)
setInterval(() => {
  loadProvinceDashboard().catch(() => {})
}, 60 * 1000)

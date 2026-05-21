import './app.css'
import './province.css'
import * as echarts from 'echarts'
import { CITY_OPTIONS } from './config'

const API_BASE = import.meta.env.VITE_TEST_API_BASE || '/api'
const app = document.querySelector('#app')
const cityCount = CITY_OPTIONS.length

app.innerHTML = `
  <div class="screen province-screen">
    <header class="top-strip neon-frame">
      <div class="top-left">
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省最低温</span>
            <strong id="headMinTemp">-- C</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">MIN</div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省最高温</span>
            <strong id="headMaxTemp">-- C</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">MAX</div>
        </div>
        <div class="wx-chip">
          <div class="wx-chip__meta">
            <span>全省平均风速</span>
            <strong id="headAvgWind">-- km/h</strong>
          </div>
          <div class="wx-chip__chart province-chip-icon">WND</div>
        </div>
      </div>
      <div class="top-title">
        <h1>辽宁省气象大屏 Test 数据演示</h1>
        <p>Mock Producer -> Kafka -> Flink Event Time -> Redis / Dashboard</p>
      </div>
      <div class="top-right">
        <div class="top-nav province-nav">
          <div class="top-controls province-controls province-city-total" role="group" aria-label="城市总数">
            <button class="btn province-city-total__btn" type="button">${cityCount} 个城市</button>
          </div>
        </div>
        <div class="clock"><strong id="clockText">--:--:--</strong></div>
      </div>
    </header>

    <main class="coord-stage">
      <section class="panel neon-frame slot p-left-big-1">
        <h2 class="panel-title">Test 省级天气趋势</h2>
        <div class="panel-body">
          <div id="provinceTrendChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot p-left-big-2">
        <h2 class="panel-title">Test 城市温湿风分布</h2>
        <div class="panel-body">
          <div id="rankLowTempChart" class="chart"></div>
        </div>
      </section>

      <section class="panel neon-frame slot p-center-small-1 province-demo-flow-panel">
        <h2 class="panel-title">Test 实时数据流向</h2>
        <div class="panel-body">
          <div class="province-demo-flow">
            <div class="province-demo-flow__path">
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">1</span>
                <strong>Mock Producer</strong>
                <small id="flowMockText">14 条/秒</small>
              </div>
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">2</span>
                <strong>Kafka Input</strong>
                <small id="flowKafkaInText">weather-test-input</small>
              </div>
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">3</span>
                <strong>Flink ETL</strong>
                <small id="flowFlinkText">事件时间 / 5s 窗口 / Watermark</small>
              </div>
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">4</span>
                <strong>Kafka Output</strong>
                <small id="flowKafkaOutText">city / trend / summary</small>
              </div>
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">5</span>
                <strong>Redis</strong>
                <small id="flowRedisText">weather:test:province:*</small>
              </div>
              <div class="province-demo-flow__node">
                <span class="province-demo-flow__tag">6</span>
                <strong>Dashboard</strong>
                <small id="flowFrontendText">前端每 5 秒刷新</small>
              </div>
            </div>
            <div class="province-demo-flow__status">
              <div class="province-demo-flow__status-row">
                <span>城市流</span>
                <strong id="flowCityStatus">等待数据</strong>
              </div>
              <div class="province-demo-flow__status-row">
                <span>趋势点</span>
                <strong id="flowTrendStatus">等待窗口</strong>
              </div>
              <div class="province-demo-flow__status-row">
                <span>汇总窗</span>
                <strong id="flowSummaryStatus">等待窗口</strong>
              </div>
              <div class="province-demo-flow__status-row">
                <span>拉取时</span>
                <strong id="flowFetchStatus">--:--:--</strong>
              </div>
            </div>
          </div>
        </div>
      </section>
    </main>
  </div>
`

const dom = {
  clockText: document.querySelector('#clockText'),
  headMinTemp: document.querySelector('#headMinTemp'),
  headMaxTemp: document.querySelector('#headMaxTemp'),
  headAvgWind: document.querySelector('#headAvgWind'),
  flowCityStatus: document.querySelector('#flowCityStatus'),
  flowTrendStatus: document.querySelector('#flowTrendStatus'),
  flowSummaryStatus: document.querySelector('#flowSummaryStatus'),
  flowFetchStatus: document.querySelector('#flowFetchStatus'),
  flowMockText: document.querySelector('#flowMockText'),
  flowKafkaInText: document.querySelector('#flowKafkaInText'),
  flowFlinkText: document.querySelector('#flowFlinkText'),
  flowKafkaOutText: document.querySelector('#flowKafkaOutText'),
  flowRedisText: document.querySelector('#flowRedisText'),
  flowFrontendText: document.querySelector('#flowFrontendText')
}

const charts = {
  trend: echarts.init(document.querySelector('#provinceTrendChart')),
  scatter: echarts.init(document.querySelector('#rankLowTempChart'))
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
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}:${String(date.getSeconds()).padStart(2, '0')}`
}

function formatDateTime(ts) {
  if (!ts) return '--:--:--'
  const date = new Date(Number(ts))
  if (Number.isNaN(date.getTime())) return '--:--:--'
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}:${String(date.getSeconds()).padStart(2, '0')}`
}

async function request(path) {
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'GET',
    headers: { Accept: 'application/json' }
  })
  if (!response.ok) throw new Error(`HTTP ${response.status}`)
  return response.json()
}

async function fetchDashboard() {
  return request('/test/weather/province/dashboard?trendLimit=24')
}

function renderTopCards(summary = {}) {
  dom.headMinTemp.textContent = fmt(summary.minTemp, ' C')
  dom.headMaxTemp.textContent = fmt(summary.maxTemp, ' C')
  dom.headAvgWind.textContent = fmt(summary.avgWindSpeed, ' km/h')
}

function renderTrend(points = []) {
  const rows = Array.isArray(points) ? points : []

  charts.trend.setOption({
    tooltip: { trigger: 'axis' },
    legend: {
      top: 2,
      right: 8,
      textStyle: { color: '#84aac2', fontSize: 12 }
    },
    grid: { left: 48, right: 22, top: 32, bottom: 26 },
    xAxis: {
      type: 'category',
      data: rows.map((item) => formatTimeLabel(item.pointTime)),
      axisLabel: { color: '#7ea1b9' },
      axisLine: { lineStyle: { color: 'rgba(90,153,187,.45)' } }
    },
    yAxis: [
      {
        type: 'value',
        name: '温湿',
        axisLabel: { color: '#7ea1b9' },
        splitLine: { lineStyle: { color: 'rgba(59,108,138,.3)' } }
      },
      {
        type: 'value',
        name: '风雨',
        axisLabel: { color: '#7ea1b9' },
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: '平均温度',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        data: rows.map((item) => toNum(item.avgTemp)),
        lineStyle: { width: 2, color: '#1af7ff' }
      },
      {
        name: '平均湿度',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        data: rows.map((item) => toNum(item.avgHumidity)),
        lineStyle: { width: 2, color: '#52f3b2' }
      },
      {
        name: '平均风速',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        data: rows.map((item) => toNum(item.avgWindSpeed)),
        lineStyle: { width: 2, color: '#ffd764' }
      },
      {
        name: '总降水',
        type: 'bar',
        yAxisIndex: 1,
        data: rows.map((item) => toNum(item.totalPrecip)),
        barMaxWidth: 14,
        itemStyle: { color: 'rgba(115,135,255,.54)' }
      }
    ]
  }, true)
}

function renderScatter(cityMetrics = []) {
  const data = (cityMetrics || [])
    .map((item) => ({
      name: item.cityName || '--',
      value: [toNum(item.temp), toNum(item.humidity), toNum(item.windSpeed)]
    }))
    .filter((item) => item.value[0] != null && item.value[1] != null)

  charts.scatter.setOption({
    tooltip: {
      trigger: 'item',
      formatter: ({ data: point }) =>
        `${point?.name || '--'}<br/>温度: ${fmt(point?.value?.[0], ' C')}<br/>湿度: ${fmt(point?.value?.[1], '%')}<br/>风速: ${fmt(point?.value?.[2], ' km/h')}`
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
      max: 12,
      dimension: 2,
      inRange: { color: ['#52f3b2', '#ffd764', '#ff7b97'] }
    },
    series: [{
      type: 'scatter',
      data,
      symbolSize: (value) => {
        const wind = toNum(value?.[2]) || 0
        return Math.max(10, Math.min(26, 10 + wind * 1.1))
      },
      itemStyle: {
        shadowBlur: 10,
        shadowColor: 'rgba(26,247,255,0.2)'
      },
      label: {
        show: true,
        formatter: (params) => params?.data?.name || '',
        color: '#9ad9f4',
        fontSize: 10,
        position: 'top'
      }
    }]
  }, true)
}

function renderFlowStatus(dashboard = {}) {
  const summary = dashboard?.summary || {}
  const trend = Array.isArray(dashboard?.trend1m) ? dashboard.trend1m : []
  const cityMetrics = Array.isArray(dashboard?.cityMetrics) ? dashboard.cityMetrics : []
  const latestCityTs = cityMetrics.reduce((max, item) => Math.max(max, Number(item?.ts) || 0), 0)
  const latestTrendTs = trend.reduce((max, item) => Math.max(max, Number(item?.pointTime) || 0), 0)
  const summaryTs = Number(summary?.windowEnd) || 0
  const fetchTs = Number(dashboard?.generatedAt) || Date.now()

  dom.flowMockText.textContent = '14 条/秒，WeatherCityEvent'
  dom.flowKafkaInText.textContent = `当前 ${cityMetrics.length || cityCount} 个城市流`
  dom.flowFlinkText.textContent = '事件时间 / 5s 窗口 / 5s Watermark'
  dom.flowKafkaOutText.textContent = '输出 city / trend / summary'
  dom.flowRedisText.textContent = cityMetrics.length > 0
    ? `已更新 ${cityMetrics.length} 个城市 key`
    : '等待 Redis 写入'
  dom.flowFrontendText.textContent = `最近刷新 ${formatDateTime(fetchTs)}`

  dom.flowCityStatus.textContent = latestCityTs
    ? `最新到达 ${formatDateTime(latestCityTs)}`
    : '等待数据'
  dom.flowTrendStatus.textContent = latestTrendTs
    ? `${trend.length} 个点，最新 ${formatDateTime(latestTrendTs)}`
    : '等待窗口'
  dom.flowSummaryStatus.textContent = summaryTs
    ? `窗口结束 ${formatDateTime(summaryTs)}`
    : '等待窗口'
  dom.flowFetchStatus.textContent = formatDateTime(fetchTs)
}

function renderDashboard(dashboard) {
  renderTopCards(dashboard?.summary || {})
  renderTrend(dashboard?.trend1m || [])
  renderScatter(dashboard?.cityMetrics || [])
  renderFlowStatus(dashboard || {})
}

function renderEmpty() {
  renderDashboard({ summary: {}, trend1m: [], cityMetrics: [] })
}

async function loadDashboard() {
  try {
    const dashboard = await fetchDashboard()
    renderDashboard(dashboard)
  } catch {
    renderEmpty()
  }
}

window.addEventListener('resize', () => {
  charts.trend.resize()
  charts.scatter.resize()
})

updateClock()
loadDashboard()
setInterval(updateClock, 1000)
setInterval(() => {
  loadDashboard().catch(() => {})
}, 5000)

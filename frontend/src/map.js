import * as echarts from 'echarts'
import { AMAP_KEY, AMAP_SECURITY_JS_CODE } from './config'

const state = {
  container: null,
  chart: null,
  amap: null,
  amapHost: null,
  amapScriptPromise: null,
  amapPolygons: [],
  amapLayers: [],
  onSelect: null,
  mapCache: new Map(),
  currentMapName: null,
  cityId: '101070201',
  cityName: '大连',
  adcode: '210200',
  mode: '2d',
  last3DError: ''
}

function buildMapName(cityId) {
  return `city-map-${cityId}`
}

function destroyAmap() {
  if (state.amapPolygons.length) {
    state.amapPolygons.forEach((polygon) => {
      try {
        polygon.off('click')
      } catch {
        // ignore
      }
    })
  }
  state.amapPolygons = []
  state.amapLayers = []
  if (state.amap) {
    try {
      state.amap.destroy()
    } catch {
      // ignore
    }
    state.amap = null
  }
  state.amapHost = null
}

function destroyEcharts() {
  if (state.chart) {
    state.chart.dispose()
    state.chart = null
  }
}

async function loadGeoJson(cityId, adcode) {
  const cacheKey = `${cityId}:${adcode || ''}`
  if (state.mapCache.has(cacheKey)) return state.mapCache.get(cacheKey)

  const urls = []
  if (cityId === '101070201') {
    urls.push('/maps/dalian.geojson')
  } else {
    urls.push(`/maps/${cityId}.geojson`)
  }
  if (adcode) {
    urls.push(`https://geo.datav.aliyun.com/areas_v3/bound/${adcode}_full.json`)
    urls.push(`https://geo.datav.aliyun.com/areas_v3/bound/${adcode}.json`)
  }

  for (const url of urls) {
    try {
      const response = await fetch(url, { cache: 'no-store' })
      if (!response.ok) continue
      const data = await response.json()
      if (data && data.type === 'FeatureCollection') {
        state.mapCache.set(cacheKey, data)
        return data
      }
    } catch {
      // try next source
    }
  }

  throw new Error(`GeoJSON not found for cityId=${cityId}`)
}

function buildOption(mapName) {
  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'item',
      backgroundColor: 'rgba(3, 20, 32, 0.95)',
      borderColor: 'rgba(26, 247, 255, 0.35)',
      textStyle: { color: '#d7f6ff' },
      formatter: (params) => `<strong>${params.name || '区域'}</strong>`
    },
    geo: {
      map: mapName,
      roam: true,
      zoom: 1.18,
      layoutCenter: ['50%', '50%'],
      layoutSize: '98%',
      itemStyle: {
        areaColor: 'rgba(20, 120, 158, 0.4)',
        borderColor: '#39f4ff',
        borderWidth: 1.2,
        shadowBlur: 20,
        shadowColor: 'rgba(39, 230, 255, 0.28)'
      },
      emphasis: {
        label: { show: true, color: '#fff' },
        itemStyle: {
          areaColor: 'rgba(31, 193, 255, 0.66)',
          borderColor: '#a0ffff',
          borderWidth: 1.4
        }
      },
      select: {
        label: { show: true, color: '#fff' },
        itemStyle: {
          areaColor: 'rgba(255, 203, 97, 0.6)',
          borderColor: '#ffe58e',
          borderWidth: 1.5
        }
      },
      label: {
        show: true,
        color: '#d7f6ff',
        fontSize: 10,
        textBorderColor: 'rgba(0,0,0,.58)',
        textBorderWidth: 2
      }
    }
  }
}

function ensureEchartsContainer() {
  if (!state.container) return null
  if (!state.chart) {
    destroyAmap()
    state.container.innerHTML = ''
    state.chart = echarts.init(state.container)
    state.chart.off('click')
    state.chart.on('click', (params) => {
      if (!params?.name) return
      state.chart.dispatchAction({ type: 'geoToggleSelect', name: params.name })
      if (state.onSelect) state.onSelect(params.name, params)
    })
  }
  return state.chart
}

async function render2DMap() {
  const chart = ensureEchartsContainer()
  if (!chart) return null
  const mapName = buildMapName(state.cityId)
  chart.showLoading({ text: `加载${state.cityName}地图中...` })
  try {
    const geoJson = await loadGeoJson(state.cityId, state.adcode)
    echarts.registerMap(mapName, geoJson)
    state.currentMapName = mapName
    chart.hideLoading()
    chart.setOption(buildOption(mapName), true)
    chart.resize()
    return chart
  } catch (error) {
    console.error('render2DMap failed:', error)
    chart.hideLoading()
    chart.setOption({
      title: {
        text: `${state.cityName}地图加载失败`,
        left: 'center',
        top: 'middle',
        textStyle: { color: '#fff', fontSize: 16 }
      }
    })
    return chart
  }
}

function ensureAmapSdk() {
  if (window.AMap) return Promise.resolve(window.AMap)
  if (state.amapScriptPromise) return state.amapScriptPromise

  state.amapScriptPromise = new Promise((resolve, reject) => {
    if (AMAP_SECURITY_JS_CODE) {
      window._AMapSecurityConfig = { securityJsCode: AMAP_SECURITY_JS_CODE }
    } else if (window._AMapSecurityConfig) {
      delete window._AMapSecurityConfig
    }
    const script = document.createElement('script')
    script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(AMAP_KEY)}&plugin=AMap.DistrictSearch`
    script.async = true
    script.onload = () => {
      if (window.AMap) resolve(window.AMap)
      else reject(new Error('AMap SDK load failed'))
    }
    script.onerror = () => reject(new Error('AMap script error'))
    document.head.appendChild(script)
  })
  return state.amapScriptPromise
}

function geometryToAmapPath(geometry) {
  if (!geometry?.type || !geometry?.coordinates) return null
  if (geometry.type === 'Polygon') {
    return geometry.coordinates.map((ring) => ring.map((coord) => [coord[0], coord[1]]))
  }
  if (geometry.type === 'MultiPolygon') {
    return geometry.coordinates.map((poly) => poly.map((ring) => ring.map((coord) => [coord[0], coord[1]])))
  }
  return null
}

function createAmapPolygons(AMap, geoJson) {
  const overlays = []
  for (const feature of geoJson?.features || []) {
    const path = geometryToAmapPath(feature?.geometry)
    if (!path) continue
    const name = feature?.properties?.name || '区域'
    const polygon = new AMap.Polygon({
      path,
      strokeColor: '#37e8ff',
      strokeWeight: 2,
      fillColor: '#1b9bc8',
      fillOpacity: 0.18,
      bubble: true,
      zIndex: 20
    })
    polygon.on('click', () => {
      if (state.onSelect) state.onSelect(name, { name })
    })
    overlays.push(polygon)
  }
  return overlays
}

async function render3DMap() {
  if (!state.container) return null
  const AMap = await ensureAmapSdk()

  destroyEcharts()
  destroyAmap()
  state.container.innerHTML = ''
  state.amapHost = document.createElement('div')
  state.amapHost.style.width = '100%'
  state.amapHost.style.height = '100%'
  state.container.appendChild(state.amapHost)
  state.amap = new AMap.Map(state.amapHost, {
    viewMode: '3D',
    zoom: 10.2,
    pitch: 65,
    rotation: 18,
    mapStyle: 'amap://styles/dark',
    zooms: [5, 18]
  })

  try {
    const satelliteLayer = new AMap.TileLayer.Satellite({ zIndex: 2 })
    const roadNetLayer = new AMap.TileLayer.RoadNet({ zIndex: 3, opacity: 0.75 })
    state.amap.add([satelliteLayer, roadNetLayer])
    state.amapLayers = [satelliteLayer, roadNetLayer]

    const geoJson = await loadGeoJson(state.cityId, state.adcode)
    const polygons = createAmapPolygons(AMap, geoJson)
    if (polygons.length) {
      state.amap.add(polygons)
      state.amapPolygons = polygons
      state.amap.setFitView(polygons, false, [36, 36, 36, 36])
      state.amap.setPitch(65)
      state.amap.setRotation(18)
    }
  } catch (error) {
    console.warn('render3DMap polygon overlay failed:', error)
    state.amap.setCity(state.cityName)
  }

  return state.amap
}

async function renderCurrentMode() {
  if (state.mode === '3d') {
    try {
      return await render3DMap()
    } catch (error) {
      console.error('3D map render failed, fallback to 2D:', error)
      state.last3DError = error?.message || String(error)
      state.mode = '2d'
      return render2DMap()
    }
  }
  return render2DMap()
}

export function initMap(container, options = {}) {
  if (!container) return null
  state.container = container
  state.onSelect = typeof options.onSelect === 'function' ? options.onSelect : null
  state.cityId = options.cityId || '101070201'
  state.cityName = options.cityName || '大连'
  state.adcode = options.adcode || '210200'
  state.mode = options.mode === '3d' ? '3d' : '2d'
  return renderCurrentMode()
}

export function updateMapCity(cityId, cityName, adcode) {
  state.cityId = cityId || state.cityId
  state.cityName = cityName || state.cityName
  state.adcode = adcode || state.adcode
  return renderCurrentMode()
}

export function setMapMode(mode = '2d') {
  state.mode = mode === '3d' ? '3d' : '2d'
  return renderCurrentMode()
}

export function getMapMode() {
  return state.mode
}

export function getLast3DError() {
  return state.last3DError || ''
}

export function resizeMap() {
  if (state.mode === '3d') {
    if (state.amap) state.amap.resize()
    return
  }
  if (state.chart) state.chart.resize()
}

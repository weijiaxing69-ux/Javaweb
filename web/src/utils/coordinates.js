const PI = Math.PI
const EARTH_RADIUS = 6378245.0
const ECCENTRICITY = 0.00669342162296594323

function outsideChina([longitude, latitude]) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271
}

function transformLatitude(x, y) {
  let value = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3
  value += (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3
  return value
}

function transformLongitude(x, y) {
  let value = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3
  value += (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3
  return value
}

export function wgs84ToGcj02(point) {
  const longitude = Number(point?.[0])
  const latitude = Number(point?.[1])
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude) || outsideChina([longitude, latitude])) return [longitude, latitude]
  let latitudeOffset = transformLatitude(longitude - 105, latitude - 35)
  let longitudeOffset = transformLongitude(longitude - 105, latitude - 35)
  const latitudeRadians = latitude / 180 * PI
  const sinLatitude = Math.sin(latitudeRadians)
  const magic = 1 - ECCENTRICITY * sinLatitude * sinLatitude
  const sqrtMagic = Math.sqrt(magic)
  latitudeOffset = latitudeOffset * 180 / ((EARTH_RADIUS * (1 - ECCENTRICITY)) / (magic * sqrtMagic) * PI)
  longitudeOffset = longitudeOffset * 180 / (EARTH_RADIUS / sqrtMagic * Math.cos(latitudeRadians) * PI)
  return [longitude + longitudeOffset, latitude + latitudeOffset]
}

export function gcj02ToWgs84(point) {
  const target = [Number(point?.[0]), Number(point?.[1])]
  if (!target.every(Number.isFinite) || outsideChina(target)) return target
  let guess = [...target]
  for (let index = 0; index < 6; index += 1) {
    const converted = wgs84ToGcj02(guess)
    guess = [guess[0] + target[0] - converted[0], guess[1] + target[1] - converted[1]]
  }
  return guess
}

export function validWgs84(longitude, latitude) {
  if (longitude == null || latitude == null || String(longitude).trim() === '' || String(latitude).trim() === '') return false
  const lon = Number(longitude)
  const lat = Number(latitude)
  return Number.isFinite(lon) && lon >= -180 && lon <= 180 && Number.isFinite(lat) && lat >= -90 && lat <= 90
}

export function parseGeometry(value) {
  if (typeof value === 'string') {
    try { return JSON.parse(value) } catch { return null }
  }
  return value && typeof value === 'object' ? value : null
}

const PI = Math.PI
const AXIS = 6378245
const ECCENTRICITY = 0.00669342162296594323

function outsideChina([longitude, latitude]) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271
}

function latitudeDelta(x, y) {
  let value = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3
  return value + (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3
}

function longitudeDelta(x, y) {
  let value = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3
  return value + (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3
}

export function wgs84ToGcj02(point) {
  const [longitude, latitude] = point.map(Number)
  if (outsideChina([longitude, latitude])) return [longitude, latitude]
  let dLat = latitudeDelta(longitude - 105, latitude - 35)
  let dLon = longitudeDelta(longitude - 105, latitude - 35)
  const radLat = latitude / 180 * PI
  let magic = Math.sin(radLat)
  magic = 1 - ECCENTRICITY * magic * magic
  const rootMagic = Math.sqrt(magic)
  dLat = dLat * 180 / ((AXIS * (1 - ECCENTRICITY)) / (magic * rootMagic) * PI)
  dLon = dLon * 180 / (AXIS / rootMagic * Math.cos(radLat) * PI)
  return [longitude + dLon, latitude + dLat]
}

export function gcj02ToWgs84(point) {
  const [longitude, latitude] = point.map(Number)
  if (outsideChina([longitude, latitude])) return [longitude, latitude]
  let guess = [longitude, latitude]
  for (let i = 0; i < 8; i += 1) {
    const projected = wgs84ToGcj02(guess)
    const errorLon = projected[0] - longitude
    const errorLat = projected[1] - latitude
    guess = [guess[0] - errorLon, guess[1] - errorLat]
    if (Math.max(Math.abs(errorLon), Math.abs(errorLat)) < 1e-7) break
  }
  return guess
}

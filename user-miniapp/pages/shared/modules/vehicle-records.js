const { parseUpdateTimeToTimestamp } = require('../../../common/vehicleState')

function parseCoordinate(value) {
  if (value === null || value === undefined || value === '') {
    return null
  }

  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function isValidLatitude(value) {
  return typeof value === 'number' && value >= -90 && value <= 90
}

function isValidLongitude(value) {
  return typeof value === 'number' && value >= -180 && value <= 180
}

function normalizeCoordinatePair(latitudeValue, longitudeValue) {
  const latitude = parseCoordinate(latitudeValue)
  const longitude = parseCoordinate(longitudeValue)

  if (latitude === null || longitude === null) {
    return {
      latitude: null,
      longitude: null
    }
  }

  if (isValidLatitude(latitude) && isValidLongitude(longitude)) {
    return { latitude, longitude }
  }

  if (isValidLatitude(longitude) && isValidLongitude(latitude)) {
    return {
      latitude: longitude,
      longitude: latitude
    }
  }

  return {
    latitude: null,
    longitude: null
  }
}

function hasUsableLocation(item) {
  const location = normalizeCoordinatePair(item && item.latitude, item && item.longitude)
  return location.latitude !== null && location.longitude !== null
}

function shouldReplaceVehicleRecord(currentItem, nextItem) {
  const currentUpdateAt = parseUpdateTimeToTimestamp(currentItem && currentItem.updateTime)
  const nextUpdateAt = parseUpdateTimeToTimestamp(nextItem && nextItem.updateTime)

  if (currentUpdateAt !== null && nextUpdateAt !== null && currentUpdateAt !== nextUpdateAt) {
    return nextUpdateAt > currentUpdateAt
  }

  if (currentUpdateAt === null && nextUpdateAt !== null) {
    return true
  }

  if (currentUpdateAt !== null && nextUpdateAt === null) {
    return false
  }

  const currentHasLocation = hasUsableLocation(currentItem)
  const nextHasLocation = hasUsableLocation(nextItem)

  if (currentHasLocation !== nextHasLocation) {
    return nextHasLocation
  }

  return true
}

function dedupeVehicleRecordsById(vehicles) {
  const list = Array.isArray(vehicles) ? vehicles : []
  const deduped = []
  const indexMap = {}

  list.forEach((item) => {
    if (!item || !item.vehicleId) {
      deduped.push(item)
      return
    }

    const key = String(item.vehicleId)
    const existingIndex = indexMap[key]

    if (existingIndex === undefined) {
      indexMap[key] = deduped.length
      deduped.push(item)
      return
    }

    if (shouldReplaceVehicleRecord(deduped[existingIndex], item)) {
      deduped[existingIndex] = item
    }
  })

  return deduped.filter(Boolean)
}

function buildVehicleDataMap(vehicles) {
  const vehicleDataMap = {}

  ;(Array.isArray(vehicles) ? vehicles : []).forEach((item) => {
    if (item && item.vehicleId) {
      vehicleDataMap[String(item.vehicleId)] = item
    }
  })

  return vehicleDataMap
}

function mergeVehicleRecords(previousVehicles, nextVehicles) {
  const mergedMap = buildVehicleDataMap(previousVehicles)

  ;(Array.isArray(nextVehicles) ? nextVehicles : []).forEach((item) => {
    if (!item || !item.vehicleId) {
      return
    }

    const key = String(item.vehicleId)
    const currentItem = mergedMap[key]
    if (!currentItem || shouldReplaceVehicleRecord(currentItem, item)) {
      mergedMap[key] = item
    }
  })

  return Object.values(mergedMap)
}

function resolveIncomingVehicleRecords(vehicles, previousVehicles, previousMotionMap) {
  const previousVehicleDataMap = buildVehicleDataMap(previousVehicles)
  const motionMap = previousMotionMap || {}

  return (Array.isArray(vehicles) ? vehicles : []).map((item) => {
    if (!item || !item.vehicleId) {
      return item
    }

    const previousMotion = motionMap[item.vehicleId] || null
    const previousVehicle = previousVehicleDataMap[String(item.vehicleId)] || null
    const incomingUpdateAt = parseUpdateTimeToTimestamp(item.updateTime)
    const previousUpdateAt = previousMotion && Number.isFinite(previousMotion.timestamp)
      ? previousMotion.timestamp
      : parseUpdateTimeToTimestamp(previousVehicle && previousVehicle.updateTime)

    if (
      incomingUpdateAt !== null
      && previousUpdateAt !== null
      && incomingUpdateAt < previousUpdateAt
      && previousVehicle
    ) {
      return previousVehicle
    }

    return item
  })
}

module.exports = {
  normalizeCoordinatePair,
  shouldReplaceVehicleRecord,
  dedupeVehicleRecordsById,
  buildVehicleDataMap,
  mergeVehicleRecords,
  resolveIncomingVehicleRecords
}

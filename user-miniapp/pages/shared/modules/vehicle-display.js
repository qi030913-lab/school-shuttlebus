const { calculateDistanceMeters } = require('../../../common/vehicleState')

function formatDistance(distanceMeters) {
  if (distanceMeters < 1000) {
    return `${Math.round(distanceMeters)}m`
  }
  if (distanceMeters < 10000) {
    return `${(distanceMeters / 1000).toFixed(1)}km`
  }
  return `${Math.round(distanceMeters / 1000)}km`
}

function formatCoordinateText(value) {
  return value !== null ? Number(value).toFixed(6) : '--'
}

function formatClock(date) {
  const hh = String(date.getHours()).padStart(2, '0')
  const mm = String(date.getMinutes()).padStart(2, '0')
  const ss = String(date.getSeconds()).padStart(2, '0')
  return `${hh}:${mm}:${ss}`
}

function formatDateTime(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hh = String(date.getHours()).padStart(2, '0')
  const mm = String(date.getMinutes()).padStart(2, '0')
  const ss = String(date.getSeconds()).padStart(2, '0')
  return `${year}-${month}-${day} ${hh}:${mm}:${ss}`
}

function formatUpdateTime(value) {
  if (!value) {
    return '--'
  }

  if (Array.isArray(value) && value.length >= 6) {
    const [year, month, day, hour, minute, second] = value
    return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')} ${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
  }

  if (typeof value === 'string') {
    return value.replace('T', ' ').slice(0, 19)
  }

  if (typeof value === 'number') {
    return formatDateTime(new Date(value))
  }

  if (typeof value === 'object') {
    const year = value.year
    const month = value.monthValue || value.month
    const day = value.dayOfMonth || value.day
    const hour = value.hour
    const minute = value.minute
    const second = value.second

    if (
      year !== undefined
      && month !== undefined
      && day !== undefined
      && hour !== undefined
      && minute !== undefined
      && second !== undefined
    ) {
      return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')} ${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
    }
  }

  return '--'
}

function buildVehicleStatusPresentation(status) {
  const normalizedStatus = status || 'UNKNOWN'
  const statusTextMap = {
    RUNNING: '运行中',
    STOPPED: '已收车',
    UNKNOWN: '待更新'
  }
  const statusClassMap = {
    RUNNING: 'vehicle-status-running',
    STOPPED: 'vehicle-status-stopped',
    UNKNOWN: 'vehicle-status-idle'
  }

  return {
    status: normalizedStatus,
    statusText: statusTextMap[normalizedStatus] || statusTextMap.UNKNOWN,
    statusClass: statusClassMap[normalizedStatus] || statusClassMap.UNKNOWN
  }
}

function getVehicleDistanceText(userLocation, latitude, longitude) {
  if (!userLocation || latitude === null || longitude === null) {
    return '未开启用户定位'
  }

  const distanceMeters = calculateDistanceMeters(
    userLocation.latitude,
    userLocation.longitude,
    latitude,
    longitude
  )

  return `距离你${formatDistance(distanceMeters)}`
}

function buildVehicleSpeedPresentation(speed) {
  const normalizedSpeed = Number(speed || 0)
  return {
    speedText: `${normalizedSpeed.toFixed(1)} m/s`,
    speedValueText: normalizedSpeed.toFixed(1),
    speedUnitText: 'm/s'
  }
}

function buildVehicleCoordinatePresentation(latitude, longitude) {
  return {
    latitudeText: formatCoordinateText(latitude),
    longitudeText: formatCoordinateText(longitude),
    coordinateStateText: latitude !== null && longitude !== null ? '已定位' : '未定位'
  }
}

module.exports = {
  formatClock,
  formatUpdateTime,
  buildVehicleStatusPresentation,
  getVehicleDistanceText,
  buildVehicleSpeedPresentation,
  buildVehicleCoordinatePresentation
}

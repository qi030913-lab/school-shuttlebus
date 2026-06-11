const VEHICLE_MARKER_ID_MOD = 1000000000

module.exports = {
  findMarkerClusterByCoordinate(clusters, latitude, longitude) {
    return clusters.find(cluster => (
      cluster.latitude === latitude && cluster.longitude === longitude
    ))
  },

  getClusterStatus(items) {
    return items.some(item => item.status === 'RUNNING') ? 'RUNNING' : 'STOPPED'
  },

  buildVehicleMarkerLabel(items) {
    if (!items.length) {
      return ''
    }

    if (items.length === 1) {
      return items[0].vehicleId
    }

    return `${items[0].vehicleId} 等${items.length}辆`
  },

  buildVehicleMarkerId(items) {
    const seed = items
      .map(item => item.vehicleId || '')
      .filter(Boolean)
      .sort()
      .join('|') || 'vehicle-marker'

    let hash = 0
    for (let i = 0; i < seed.length; i += 1) {
      hash = ((hash << 5) - hash + seed.charCodeAt(i)) | 0
    }

    return (Math.abs(hash) % VEHICLE_MARKER_ID_MOD) + 1
  },

  buildVehicleMarkerBadge(items, clusterStatus) {
    const content = this.buildVehicleMarkerLabel(items)
    const bgColor = clusterStatus === 'RUNNING' ? '#0f766e' : '#9aa8b4'

    if (this.isAndroidPlatform()) {
      return {
        label: {
          content,
          color: '#ffffff',
          fontSize: 10,
          padding: 4,
          borderRadius: 12,
          bgColor,
          borderColor: bgColor,
          borderWidth: 1,
          textAlign: 'center',
          anchorX: 0,
          anchorY: -36
        }
      }
    }

    return {
      callout: {
        content,
        display: 'ALWAYS',
        fontSize: 10,
        padding: 4,
        borderRadius: 12,
        color: '#ffffff',
        bgColor,
        borderColor: bgColor,
        borderWidth: 1
      }
    }
  }
}

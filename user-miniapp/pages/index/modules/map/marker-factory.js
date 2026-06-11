const USER_MARKER_ID = 1000000001
const VEHICLE_MARKER_ICON = '/assets/bus-marker.png'
const USER_MARKER_ICON = '/assets/user-marker.png'

module.exports = {
  buildUserMarker() {
    if (!this.userLocation) {
      return null
    }

    return {
      id: USER_MARKER_ID,
      latitude: this.userLocation.latitude,
      longitude: this.userLocation.longitude,
      iconPath: USER_MARKER_ICON,
      width: 28,
      height: 28,
      anchor: {
        x: 0.5,
        y: 0.5
      },
      callout: {
        content: '我',
        display: 'BYCLICK',
        fontSize: 11,
        padding: 4,
        borderRadius: 12,
        color: '#0f172a',
        bgColor: '#ffffff',
        borderColor: '#93c5fd',
        borderWidth: 1
      }
    }
  },

  buildDistanceLines(vehicles) {
    if (!this.userLocation) {
      return []
    }

    return vehicles
      .filter(item => item.latitude !== null && item.longitude !== null)
      .map(item => ({
        points: [
          {
            latitude: this.userLocation.latitude,
            longitude: this.userLocation.longitude
          },
          {
            latitude: item.latitude,
            longitude: item.longitude
          }
        ],
        color: item.status === 'RUNNING' ? '#0f766ecc' : '#94a3b8cc',
        width: 4,
        dottedLine: true
      }))
  },

  buildVehicleMarkers(vehicles) {
    const clusters = []

    vehicles
      .filter(item => item.latitude !== null && item.longitude !== null)
      .forEach((item) => {
        const cluster = this.findMarkerClusterByCoordinate(clusters, item.latitude, item.longitude)
        if (cluster) {
          cluster.items.push(item)
          return
        }

        clusters.push({
          latitude: item.latitude,
          longitude: item.longitude,
          items: [item]
        })
      })

    return clusters.map((cluster) => {
      const clusterStatus = this.getClusterStatus(cluster.items)
      const badgeConfig = this.buildVehicleMarkerBadge(cluster.items, clusterStatus)
      const primaryVehicle = cluster.items[0]
      const heading = typeof primaryVehicle.heading === 'number' ? primaryVehicle.heading : 0

      return {
        id: this.buildVehicleMarkerId(cluster.items),
        latitude: cluster.latitude,
        longitude: cluster.longitude,
        iconPath: VEHICLE_MARKER_ICON,
        width: cluster.items.length > 1 ? 38 : 34,
        height: cluster.items.length > 1 ? 38 : 34,
        rotation: heading,
        rotate: heading,
        anchor: {
          x: 0.5,
          y: 0.5
        },
        ...badgeConfig
      }
    })
  }
}

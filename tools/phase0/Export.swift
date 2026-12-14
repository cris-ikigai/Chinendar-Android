import Foundation
import Testing
import CelestialSystem

@Test func exportReference() throws {
    let dir = URL(fileURLWithPath: ProcessInfo.processInfo.environment["OUTPUT"]!)
    var events = "year,type,index,epochSeconds\n"
    for year in 1900...3000 {
        let data = SolarLunarData(year: year)
        for (i,date) in data.solarTerms.enumerated() {
            events += "\(year),term,\(i),\(Int(date.timeIntervalSince1970))\n"
        }
        for (i,date) in data.moonPhases.enumerated() {
            let kind = (i + Int(data.firstLunarPhase.rawValue)).isMultiple(of: 2) ? "new" : "full"
            events += "\(year),\(kind),\(i),\(Int(date.timeIntervalSince1970))\n"
        }
    }
    try events.write(to: dir.appendingPathComponent("events.csv"), atomically: true, encoding: .utf8)
    var rows = "instantUtc,zoneId,latitude,longitude,globalMonth,apparentTime,largeHour,expectedText,month,day,leap,startEpoch,nextEpoch\n"
    let sites = [("America/New_York",40.0,-74.0),("Asia/Seoul",40,135),("Asia/Shanghai",40,116),("Asia/Shanghai",34.52,108.94),("UTC",0,-180),("UTC",0,180),("Europe/Madrid",40.4,-3.7)]
    for iso in ["2024-10-09T15:43:00Z","2024-03-10T07:00:00Z","2025-07-25T00:00:00Z","2026-12-21T23:59:00Z","2024-11-03T06:00:00Z","1902-01-01T00:00:00Z","2999-12-01T00:00:00Z"] {
        let date = ISO8601DateFormatter().date(from: iso)!
        for (zone,lat,lon) in sites {
            for mode in 0..<8 {
                let global = mode & 1 != 0, apparent = mode & 2 != 0, large = mode & 4 != 0
                let c = ChineseCalendar(time: date, timezone: TimeZone(identifier: zone)!, location: GeoLocation(lat: lat, lon: lon), globalMonth: global, apparentTime: apparent, largeHour: large)
                rows += "\(iso),\(zone),\(lat),\(lon),\(global),\(apparent),\(large),\(c.dateString)\(c.timeString),\(c.nominalMonth),\(c.day),\(c.isLeapMonth),\(c.startOfDay.timeIntervalSince1970),\(c.startOfNextDay.timeIntervalSince1970)\n"
            }
        }
    }
    try rows.write(to: dir.appendingPathComponent("calendar.csv"), atomically: true, encoding: .utf8)
}

// Compare both sides of solar terms, new moons, civil and apparent midnight.
@Test func exportBoundaries() throws {
    let dir = URL(fileURLWithPath: ProcessInfo.processInfo.environment["OUTPUT"]!)
    let zone = TimeZone(identifier: "Asia/Shanghai")!
    let site = GeoLocation(lat: 34.52, lon: 108.94)
    var rows = "epochSeconds,globalMonth,apparentTime,largeHour,month,day,leap,hour,quarter,minor,text\n"
    for year in [2024, 2025, 2033, 2034] {
        let data = SolarLunarData(year: year)
        let first = data.firstLunarPhase == .newMoon ? 0 : 1
        let moons = data.moonPhases.enumerated().filter { $0.offset % 2 == first }.map(\.element)
        for mode in 0..<8 {
            let global = mode & 1 != 0, apparent = mode & 2 != 0, large = mode & 4 != 0
            func read(_ t: Date) -> ChineseCalendar {
                ChineseCalendar(time: t, timezone: zone, location: site, globalMonth: global, apparentTime: apparent, largeHour: large)
            }
            let start = read(moons[0]).startOfDay
            let hours = [0,144,864,3600,7200].map { start + Double($0) }
            for event in data.solarTerms + moons + hours {
                for delta in [-1,0,1] {
                    let t = Date(timeIntervalSince1970: floor(event.timeIntervalSince1970) + Double(delta))
                    let c = read(t)
                    rows += "\(Int(t.timeIntervalSince1970)),\(global),\(apparent),\(large),\(c.nominalMonth),\(c.day),\(c.isLeapMonth),\(c.hour),\(c.quarterMajor),\(c.quarterMinor),\(c.dateString)\(c.timeString)\n"
                }
            }
        }
    }
    try rows.write(to: dir.appendingPathComponent("boundaries.csv"), atomically: true, encoding: .utf8)
}

@Test func exportSky() throws {
    let dir = URL(fileURLWithPath: ProcessInfo.processInfo.environment["OUTPUT"]!)
    let sites = [("Europe/Madrid",40.4168,-3.7038),("Europe/Oslo",69.65,18.96),
                 ("Asia/Shanghai",34.52,108.94),("America/New_York",40.0,-74.0),
                 ("Australia/Sydney",-33.86,151.21),("UTC",0.0,0.0)]
    var rows = "instant,zone,lat,lon,apparent,moon,mercury,venus,mars,jupiter,saturn,midnight,sunrise,noon,sunset,moonrise,highMoon,moonset\n"
    for iso in ["2026-03-08T07:00:00Z","2026-06-21T12:00:00Z","2026-12-21T12:00:00Z","2026-11-01T06:00:00Z","2026-12-14T10:15:00Z","2024-02-29T23:59:59Z"] {
        let date = ISO8601DateFormatter().date(from: iso)!
        for (zone,lat,lon) in sites {
            for mode in 0...2 {
                let loc = mode==0 ? nil : GeoLocation(lat:lat,lon:lon)
                var cal = ChineseCalendar(time:date,timezone:TimeZone(identifier:zone)!,location:loc,apparentTime:mode==2)
                let p = cal.planetPosition
                let s = cal.getSunTimes(for:.current)
                let m = cal.getMoonTimes(for:.current)
                let positions = [p.moon,p.mercury,p.venus,p.mars,p.jupiter,p.saturn].map { String($0.pos) }
                let times = [s.midnight,s.sunrise,s.noon,s.sunset,m.moonrise,m.highMoon,m.moonset].map { x in
                    x.map { String($0.date.timeIntervalSince1970) } ?? "-"
                }
                let fields = [iso,zone,mode==0 ? "-" : String(lat),mode==0 ? "-" : String(lon),String(mode==2)]
                rows += (fields + positions + times).joined(separator:",") + "\n"
            }
        }
    }
    try rows.write(to: dir.appendingPathComponent("sky.csv"), atomically:true,encoding:.utf8)
}

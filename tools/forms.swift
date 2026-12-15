// Run from the repo root on macOS with the path to a checkout of
// https://github.com/yuhonas/free-exercise-db (Unlicense) as argument 1.
import Foundation
import ImageIO

struct Reference: Decodable { let name: String; let images: [String] }
struct Exercise: Decodable { let name: String }
let root = URL(fileURLWithPath: CommandLine.arguments[1])
let assets = URL(fileURLWithPath: "app/src/main/assets", isDirectory: true)
let refs = try JSONDecoder().decode([Reference].self, from: Data(contentsOf: root.appendingPathComponent("dist/exercises.json")))
let catalog = try JSONDecoder().decode([Exercise].self, from: Data(contentsOf: assets.appendingPathComponent("exercises_db.json")))
var index = [String:String]()
var pairs = Set<[Data]>()
let dir = assets.appendingPathComponent("forms")
try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
for item in catalog {
    guard let ref = refs.first(where: { $0.name == item.name }), ref.images.count == 2 else { continue }
    try autoreleasepool {
        let pair = try ref.images.map { try Data(contentsOf: root.appendingPathComponent("exercises/" + $0)) }
        guard pair[0] != pair[1], pairs.insert(pair).inserted else { print("Duplicate", item.name); return }
        let frames = pair.compactMap { data -> CGImage? in
            guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
            return CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceThumbnailMaxPixelSize: 320
            ] as CFDictionary)
        }
        guard frames.count == 2, frames[0].width == frames[1].width, frames[0].height == frames[1].height else {
            print("Incomplete pair", item.name); return
        }
        let file = String(ref.images[0].split(separator: "/")[0]) + ".gif"
        let url = dir.appendingPathComponent(file)
        let dest = CGImageDestinationCreateWithURL(url as CFURL, "com.compuserve.gif" as CFString, 2, nil)!
        CGImageDestinationSetProperties(dest, [kCGImagePropertyGIFDictionary: [kCGImagePropertyGIFLoopCount: 0]] as CFDictionary)
        for frame in frames {
            CGImageDestinationAddImage(dest, frame, [kCGImagePropertyGIFDictionary: [kCGImagePropertyGIFDelayTime: 1.1]] as CFDictionary)
        }
        precondition(CGImageDestinationFinalize(dest))
        let source = CGImageSourceCreateWithURL(url as CFURL, nil)!
        precondition(CGImageSourceGetCount(source) == 2)
        index[item.name.lowercased()] = file
    }
}
try JSONSerialization.data(withJSONObject: index, options: [.sortedKeys, .prettyPrinted]).write(to: assets.appendingPathComponent("forms.json"))
print(index.count, "demos for", catalog.count, "exercises")

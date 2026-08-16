import AVFoundation
import Flutter
import UIKit

@main
@objc class AppDelegate: FlutterAppDelegate, FlutterImplicitEngineDelegate {
  override func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
  ) -> Bool {
    return super.application(application, didFinishLaunchingWithOptions: launchOptions)
  }

  func didInitializeImplicitFlutterEngine(_ engineBridge: FlutterImplicitEngineBridge) {
    GeneratedPluginRegistrant.register(with: engineBridge.pluginRegistry)

    // 音频提取通道：使用 AVAssetExportSession 从视频中导出音轨
    let channel = FlutterMethodChannel(
      name: "com.young.douyinkit/audio_extract",
      binaryMessenger: engineBridge.applicationRegistrar.messenger()
    )
    channel.setMethodCallHandler { call, result in
      guard call.method == "extractAudio" else {
        result(FlutterMethodNotImplemented)
        return
      }
      guard let args = call.arguments as? [String: String],
            let videoPath = args["videoPath"],
            let outputPath = args["outputPath"] else {
        result(FlutterError(code: "INVALID_ARGS", message: "videoPath/outputPath 不能为空", details: nil))
        return
      }
      self.exportAudio(videoPath: videoPath, outputPath: outputPath, result: result)
    }
  }

  /// 使用 AVAssetExportSession(AppleM4A预设) 提取音频
  private func exportAudio(videoPath: String, outputPath: String, result: @escaping FlutterResult) {
    let asset = AVURLAsset(url: URL(fileURLWithPath: videoPath))
    guard let exportSession = AVAssetExportSession(
      asset: asset,
      presetName: AVAssetExportPresetAppleM4A
    ) else {
      result(FlutterError(code: "EXTRACT_FAILED", message: "无法创建音频导出会话", details: nil))
      return
    }

    let outputURL = URL(fileURLWithPath: outputPath)
    try? FileManager.default.removeItem(at: outputURL)
    exportSession.outputURL = outputURL
    exportSession.outputFileType = AVFileType.m4a

    exportSession.exportAsynchronously {
      DispatchQueue.main.async {
        switch exportSession.status {
        case .completed:
          result(outputPath)
        default:
          result(FlutterError(
            code: "EXTRACT_FAILED",
            message: exportSession.error?.localizedDescription ?? "音频提取失败",
            details: nil
          ))
        }
      }
    }
  }
}

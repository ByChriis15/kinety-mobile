import Foundation
import UIKit
import CoreImage
import WebRTC
import Shared

/// Convierte un Data de Swift en KotlinByteArray para pasarlo al módulo compartido.
private func dataToKotlinByteArray(_ data: Data) -> KotlinByteArray {
    let bytes = KotlinByteArray(size: Int32(data.count))
    data.withUnsafeBytes { rawBuffer in
        guard let base = rawBuffer.bindMemory(to: Int8.self).baseAddress else { return }
        for idx in 0..<data.count {
            bytes.set(index: Int32(idx), value: base[idx])
        }
    }
    return bytes
}

/// Capturador ligero del último frame recibido por WebRTC para generar capturas PNG bajo demanda.
private final class LatestFrameCaptureRenderer: NSObject, RTCVideoRenderer {
    private let lock = NSLock()
    private var latestFrame: RTCVideoFrame?
    private let ciContext = CIContext()

    func setSize(_ size: CGSize) {}

    func renderFrame(_ frame: RTCVideoFrame?) {
        guard let frame = frame else { return }
        lock.lock()
        latestFrame = frame
        lock.unlock()
    }

    func capturePngData() -> Data? {
        lock.lock()
        let frame = latestFrame
        lock.unlock()
        guard let frame = frame else { return nil }
        if let cvBuffer = frame.buffer as? RTCCVPixelBuffer {
            let ciImage = CIImage(cvPixelBuffer: cvBuffer.pixelBuffer)
            guard let cgImage = ciContext.createCGImage(ciImage, from: ciImage.extent) else { return nil }
            return UIImage(cgImage: cgImage).pngData()
        }
        return nil
    }
}

final class SwiftWebRtcEngineFactory: NSObject, IosRtcEngineFactory {
    func create(
        onStateChange: @escaping (String) -> Void,
        onHasVideoTrack: @escaping (KotlinBoolean) -> Void,
        onLocalAnswer: @escaping (String, String) -> Void,
        onLocalIceCandidate: @escaping (String, String?, KotlinInt, String) -> Void
    ) -> IosRtcEngine {
        return SwiftWebRtcEngine(
            onStateChange: onStateChange,
            onHasVideoTrack: { hasTrack in onHasVideoTrack(KotlinBoolean(bool: hasTrack)) },
            onLocalAnswer: onLocalAnswer,
            onLocalIceCandidate: { cand, mid, mLine, hostId in
                onLocalIceCandidate(cand, mid, KotlinInt(int: Int32(mLine)), hostId)
            }
        )
    }
}

final class SwiftWebRtcEngine: NSObject, IosRtcEngine, RTCPeerConnectionDelegate {
    private static let factory: RTCPeerConnectionFactory = {
        RTCInitializeSSL()
        let decoderFactory = RTCDefaultVideoDecoderFactory()
        let encoderFactory = RTCDefaultVideoEncoderFactory()
        return RTCPeerConnectionFactory(encoderFactory: encoderFactory, decoderFactory: decoderFactory)
    }()

    private let rtcQueue = DispatchQueue(label: "com.seally.kinety.rtc", qos: .userInitiated)
    private let onStateChange: (String) -> Void
    private let onHasVideoTrack: (Bool) -> Void
    private let onLocalAnswer: (String, String) -> Void
    private let onLocalIceCandidate: (String, String?, Int, String) -> Void

    private var peerConnection: RTCPeerConnection?
    private var currentHostPeerId: String = ""
    private var remoteDescriptionSet = false
    private var pendingIce: [RTCIceCandidate] = []
    private var attachedTrack: RTCVideoTrack?
    private weak var videoView: RTCMTLVideoView?
    private let frameCapturer = LatestFrameCaptureRenderer()

    init(
        onStateChange: @escaping (String) -> Void,
        onHasVideoTrack: @escaping (Bool) -> Void,
        onLocalAnswer: @escaping (String, String) -> Void,
        onLocalIceCandidate: @escaping (String, String?, Int, String) -> Void
    ) {
        self.onStateChange = onStateChange
        self.onHasVideoTrack = onHasVideoTrack
        self.onLocalAnswer = onLocalAnswer
        self.onLocalIceCandidate = onLocalIceCandidate
        super.init()
    }

    func createVideoView() -> UIView {
        let view = RTCMTLVideoView(frame: .zero)
        view.videoContentMode = .scaleAspectFit
        view.backgroundColor = .black
        videoView = view
        rtcQueue.async { [weak self] in
            guard let self = self, let track = self.attachedTrack else { return }
            DispatchQueue.main.async {
                track.add(view)
            }
        }
        return view
    }

    func handleRemoteOffer(sdp: String, hostPeerId: String, iceServersJson: String) {
        rtcQueue.async { [weak self] in
            guard let self = self else { return }
            self.resetPeerOnQueue(nextState: "CONNECTING")
            self.currentHostPeerId = hostPeerId

            let config = RTCConfiguration()
            config.sdpSemantics = .unifiedPlan
            config.continualGatheringPolicy = .gatherContinually
            config.iceServers = self.parseIceServers(iceServersJson)

            let constraints = RTCMediaConstraints(mandatoryConstraints: nil, optionalConstraints: nil)
            guard let pc = Self.factory.peerConnection(with: config, constraints: constraints, delegate: self) else {
                self.emitState("FAILED")
                return
            }
            self.peerConnection = pc

            let remoteDesc = RTCSessionDescription(type: .offer, sdp: sdp)
            pc.setRemoteDescription(remoteDesc) { [weak self] err in
                guard let self = self else { return }
                if err != nil {
                    self.emitState("FAILED")
                    return
                }
                self.rtcQueue.async {
                    self.remoteDescriptionSet = true
                    self.drainPendingIceOnQueue()
                    let answerConstraints = RTCMediaConstraints(
                        mandatoryConstraints: [
                            "OfferToReceiveVideo": "true",
                            "OfferToReceiveAudio": "false"
                        ],
                        optionalConstraints: nil
                    )
                    pc.answer(for: answerConstraints) { [weak self] answerSdp, answerErr in
                        guard let self = self, let answerSdp = answerSdp, answerErr == nil else {
                            self?.emitState("FAILED")
                            return
                        }
                        pc.setLocalDescription(answerSdp) { [weak self] localErr in
                            guard let self = self, localErr == nil else {
                                self?.emitState("FAILED")
                                return
                            }
                            self.onLocalAnswer(answerSdp.sdp, hostPeerId)
                        }
                    }
                }
            }
        }
    }

    func addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int32) {
        rtcQueue.async { [weak self] in
            guard let self = self else { return }
            let ice = RTCIceCandidate(sdp: candidate, sdpMLineIndex: sdpMLineIndex, sdpMid: sdpMid)
            if self.remoteDescriptionSet, let pc = self.peerConnection {
                pc.add(ice) { _ in }
            } else {
                self.pendingIce.append(ice)
            }
        }
    }

    func resetPeer() {
        rtcQueue.async { [weak self] in
            self?.resetPeerOnQueue(nextState: "WAITING_HOST")
        }
    }

    func captureCurrentFramePng(onResult: @escaping (KotlinByteArray?) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let data = self?.frameCapturer.capturePngData()
            let kotlinBytes = data.map(dataToKotlinByteArray)
            DispatchQueue.main.async {
                onResult(kotlinBytes)
            }
        }
    }

    func dispose() {
        rtcQueue.async { [weak self] in
            self?.resetPeerOnQueue(nextState: "DISCONNECTED")
        }
    }

    // MARK: - Helpers

    private func resetPeerOnQueue(nextState: String) {
        if let oldTrack = attachedTrack {
            oldTrack.remove(frameCapturer)
            if let view = videoView {
                DispatchQueue.main.async { oldTrack.remove(view) }
            }
            attachedTrack = nil
        }
        peerConnection?.close()
        peerConnection = nil
        remoteDescriptionSet = false
        pendingIce.removeAll()
        onHasVideoTrack(false)
        emitState(nextState)
    }

    private func drainPendingIceOnQueue() {
        guard let pc = peerConnection else { return }
        for cand in pendingIce {
            pc.add(cand) { _ in }
        }
        pendingIce.removeAll()
    }

    private func emitState(_ state: String) {
        DispatchQueue.main.async { [weak self] in
            self?.onStateChange(state)
        }
    }

    private func parseIceServers(_ json: String) -> [RTCIceServer] {
        guard let data = json.data(using: .utf8),
              let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return defaultIceServers()
        }
        let parsed: [RTCIceServer] = arr.compactMap { item in
            guard let urls = item["urls"] as? [String], !urls.isEmpty else { return nil }
            let username = item["username"] as? String
            let credential = item["credential"] as? String
            return RTCIceServer(urlStrings: urls, username: username, credential: credential)
        }
        return parsed.isEmpty ? defaultIceServers() : parsed
    }

    private func defaultIceServers() -> [RTCIceServer] {
        [RTCIceServer(urlStrings: ["stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302"])]
    }

    // MARK: - RTCPeerConnectionDelegate

    func peerConnection(_ peerConnection: RTCPeerConnection, didChange stateChanged: RTCSignalingState) {}

    func peerConnection(_ peerConnection: RTCPeerConnection, didAdd stream: RTCMediaStream) {
        if let track = stream.videoTracks.first {
            attachVideoTrack(track)
        }
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove stream: RTCMediaStream) {}

    func peerConnectionShouldNegotiate(_ peerConnection: RTCPeerConnection) {}

    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceConnectionState) {
        switch newState {
        case .connected, .completed: emitState("CONNECTED")
        case .checking: emitState("CONNECTING")
        case .disconnected: emitState("DISCONNECTED")
        case .failed: emitState("FAILED")
        case .closed: emitState("WAITING_HOST")
        default: break
        }
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceGatheringState) {}

    func peerConnection(_ peerConnection: RTCPeerConnection, didGenerate candidate: RTCIceCandidate) {
        let hostId = currentHostPeerId
        guard !hostId.isEmpty else { return }
        onLocalIceCandidate(candidate.sdp, candidate.sdpMid, Int(candidate.sdpMLineIndex), hostId)
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove candidates: [RTCIceCandidate]) {}

    func peerConnection(_ peerConnection: RTCPeerConnection, didOpen dataChannel: RTCDataChannel) {}

    func peerConnection(_ peerConnection: RTCPeerConnection, didStartReceivingOn transceiver: RTCRtpTransceiver) {
        if let track = transceiver.receiver.track as? RTCVideoTrack {
            attachVideoTrack(track)
        }
    }

    private func attachVideoTrack(_ track: RTCVideoTrack) {
        rtcQueue.async { [weak self] in
            guard let self = self else { return }
            self.attachedTrack = track
            track.add(self.frameCapturer)
            DispatchQueue.main.async {
                if let view = self.videoView {
                    track.add(view)
                }
                self.onHasVideoTrack(true)
                self.onStateChange("CONNECTED")
            }
        }
    }
}

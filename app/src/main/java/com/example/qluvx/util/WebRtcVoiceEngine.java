package com.example.qluvx.util;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.qluvx.data.FirestoreProvider;
import com.example.qluvx.data.VelvetLiveRepository;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.DataChannel;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.audio.JavaAudioDeviceModule;

/**
 * Native Android Peer-to-Peer WebRTC Audio Engine using Cloud Firestore
 * rooms/main_lounge/signals for SDP Offer/Answer and ICE Candidate exchange.
 */
public class WebRtcVoiceEngine {

    private static final String TAG = "VelvetWebRTC";

    public interface StatusListener {
        void onConnectionStateChanged(int connectedPeers, @NonNull String statusText);
    }

    private static boolean factoryInitialized = false;

    private final Context appContext;
    private final FirebaseFirestore db;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, PeerConnection> peerConnections = new ConcurrentHashMap<>();
    private final List<PeerConnection.IceServer> iceServers;

    @Nullable
    private PeerConnectionFactory factory;
    @Nullable
    private AudioSource localAudioSource;
    @Nullable
    private AudioTrack localAudioTrack;
    @Nullable
    private ListenerRegistration signalListener;
    @Nullable
    private StatusListener statusListener;

    private String myUid = "";
    private boolean isRunning = false;
    private boolean isMuted = false;

    public WebRtcVoiceEngine(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.db = FirestoreProvider.getDb(this.appContext);
        this.iceServers = new ArrayList<>();
        this.iceServers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
        this.iceServers.add(PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());
    }

    public void start(@NonNull String currentUid, @Nullable StatusListener listener) {
        if (isRunning && currentUid.equals(myUid)) return;
        stop();

        this.myUid = currentUid;
        this.statusListener = listener;
        this.isRunning = true;
        this.isMuted = false;

        try {
            configureAudioMode(true);
            ensureFactory();

            MediaConstraints audioConstraints = new MediaConstraints();
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googEchoCancellation", "true"));
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googNoiseSuppression", "true"));
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googAutoGainControl", "true"));

            localAudioSource = factory.createAudioSource(audioConstraints);
            localAudioTrack = factory.createAudioTrack("velvet_mic_" + currentUid, localAudioSource);
            localAudioTrack.setEnabled(true);

            startSignalListener();
            notifyStatus("WebRTC Mic Live · Signaling Ready");
        } catch (Exception e) {
            Log.e(TAG, "Failed to start WebRTC audio engine", e);
            notifyStatus("Voice Ready (Local Mic)");
        }
    }

    public void setMuted(boolean muted) {
        this.isMuted = muted;
        if (localAudioTrack != null) {
            localAudioTrack.setEnabled(!muted);
        }
        notifyStatus(muted ? "Mic Muted (track.enabled=false)" : "WebRTC Mic Live");
    }

    public boolean isRunning() {
        return isRunning;
    }

    /**
     * Synchronizes active P2P WebRTC connections with all other users currently seated on mics.
     * Deterministic glare-free rule: lexicographically smaller UID sends the SDP offer.
     */
    public void syncActivePeers(@NonNull Set<String> seatedPeerUids) {
        if (!isRunning || myUid.isEmpty() || factory == null) return;

        // Close stale peer connections for users who stepped down
        Set<String> existingPeers = new HashSet<>(peerConnections.keySet());
        for (String existingUid : existingPeers) {
            if (!seatedPeerUids.contains(existingUid)) {
                closePeer(existingUid);
            }
        }

        // Initiate offers to newly seated peers where myUid < peerUid
        for (String peerUid : seatedPeerUids) {
            if (peerUid == null || peerUid.isEmpty() || peerUid.equals(myUid)) continue;
            if (!peerConnections.containsKey(peerUid) && myUid.compareTo(peerUid) < 0) {
                PeerConnection pc = getOrCreatePeerConnection(peerUid);
                if (pc != null) {
                    createAndSendOffer(peerUid, pc);
                }
            }
        }
        notifyStatus(isMuted ? "Mic Muted" : "WebRTC Audio Connected");
    }

    private void ensureFactory() {
        if (!factoryInitialized) {
            PeerConnectionFactory.InitializationOptions initOptions =
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                            .setEnableInternalTracer(false)
                            .createInitializationOptions();
            PeerConnectionFactory.initialize(initOptions);
            factoryInitialized = true;
        }
        if (factory == null) {
            JavaAudioDeviceModule adm = JavaAudioDeviceModule.builder(appContext)
                    .setUseHardwareAcousticEchoCanceler(true)
                    .setUseHardwareNoiseSuppressor(true)
                    .createAudioDeviceModule();
            factory = PeerConnectionFactory.builder()
                    .setAudioDeviceModule(adm)
                    .createPeerConnectionFactory();
            adm.release();
        }
    }

    private void startSignalListener() {
        if (signalListener != null) signalListener.remove();
        signalListener = db.collection("rooms").document(VelvetLiveRepository.MAIN_LOUNGE_ID)
                .collection("signals")
                .whereEqualTo("toUid", myUid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null || !isRunning) return;
                    for (DocumentChange change : snap.getDocumentChanges()) {
                        if (change.getType() == DocumentChange.Type.ADDED) {
                            handleIncomingSignal(change.getDocument());
                        }
                    }
                });
    }

    private void handleIncomingSignal(@NonNull DocumentSnapshot doc) {
        String fromUid = doc.getString("fromUid");
        String type = doc.getString("type");
        if (fromUid == null || fromUid.isEmpty() || type == null) {
            doc.getReference().delete();
            return;
        }

        if ("offer".equals(type)) {
            String sdp = doc.getString("sdp");
            if (sdp != null && !sdp.isEmpty()) {
                PeerConnection pc = getOrCreatePeerConnection(fromUid);
                if (pc != null) {
                    SessionDescription remoteSdp = new SessionDescription(SessionDescription.Type.OFFER, sdp);
                    pc.setRemoteDescription(new SimpleSdpObserver() {
                        @Override
                        public void onSetSuccess() {
                            createAndSendAnswer(fromUid, pc);
                        }
                    }, remoteSdp);
                }
            }
        } else if ("answer".equals(type)) {
            String sdp = doc.getString("sdp");
            PeerConnection pc = peerConnections.get(fromUid);
            if (pc != null && sdp != null && !sdp.isEmpty()) {
                SessionDescription remoteSdp = new SessionDescription(SessionDescription.Type.ANSWER, sdp);
                pc.setRemoteDescription(new SimpleSdpObserver(), remoteSdp);
            }
        } else if ("ice".equals(type)) {
            String candidate = doc.getString("candidate");
            String sdpMid = doc.getString("sdpMid");
            Long mLineIdx = doc.getLong("sdpMLineIndex");
            PeerConnection pc = getOrCreatePeerConnection(fromUid);
            if (pc != null && candidate != null && sdpMid != null && mLineIdx != null) {
                pc.addIceCandidate(new IceCandidate(sdpMid, mLineIdx.intValue(), candidate));
            }
        } else if ("bye".equals(type)) {
            closePeer(fromUid);
        }

        // Remove consumed signaling document cleanly
        doc.getReference().delete();
    }

    @Nullable
    private PeerConnection getOrCreatePeerConnection(@NonNull String peerUid) {
        PeerConnection existing = peerConnections.get(peerUid);
        if (existing != null) return existing;
        if (factory == null) return null;

        PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;

        PeerConnection pc = factory.createPeerConnection(rtcConfig, new PeerConnection.Observer() {
            @Override
            public void onSignalingChange(PeerConnection.SignalingState state) {
            }

            @Override
            public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                notifyStatus(isMuted ? "Mic Muted" : "WebRTC Live");
            }

            @Override
            public void onIceConnectionReceivingChange(boolean b) {
            }

            @Override
            public void onIceGatheringChange(PeerConnection.IceGatheringState state) {
            }

            @Override
            public void onIceCandidate(IceCandidate iceCandidate) {
                sendIceSignal(peerUid, iceCandidate);
            }

            @Override
            public void onIceCandidatesRemoved(IceCandidate[] iceCandidates) {
            }

            @Override
            public void onAddStream(MediaStream mediaStream) {
            }

            @Override
            public void onRemoveStream(MediaStream mediaStream) {
            }

            @Override
            public void onDataChannel(DataChannel dataChannel) {
            }

            @Override
            public void onRenegotiationNeeded() {
            }

            @Override
            public void onAddTrack(RtpReceiver rtpReceiver, MediaStream[] mediaStreams) {
                if (rtpReceiver.track() instanceof AudioTrack) {
                    rtpReceiver.track().setEnabled(true);
                }
                notifyStatus(isMuted ? "Mic Muted" : "WebRTC Peer Audio Live");
            }
        });

        if (pc != null && localAudioTrack != null) {
            pc.addTrack(localAudioTrack, Collections.singletonList("velvet_stream_" + myUid));
            peerConnections.put(peerUid, pc);
        }
        return pc;
    }

    private void createAndSendOffer(@NonNull String peerUid, @NonNull PeerConnection pc) {
        MediaConstraints sdpConstraints = new MediaConstraints();
        sdpConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        sdpConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"));

        pc.createOffer(new SimpleSdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sdp) {
                pc.setLocalDescription(new SimpleSdpObserver() {
                    @Override
                    public void onSetSuccess() {
                        sendSdpSignal(peerUid, "offer", sdp.description);
                    }
                }, sdp);
            }
        }, sdpConstraints);
    }

    private void createAndSendAnswer(@NonNull String peerUid, @NonNull PeerConnection pc) {
        MediaConstraints sdpConstraints = new MediaConstraints();
        sdpConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        sdpConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"));

        pc.createAnswer(new SimpleSdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sdp) {
                pc.setLocalDescription(new SimpleSdpObserver() {
                    @Override
                    public void onSetSuccess() {
                        sendSdpSignal(peerUid, "answer", sdp.description);
                    }
                }, sdp);
            }
        }, sdpConstraints);
    }

    private void sendSdpSignal(@NonNull String toUid, @NonNull String type, @NonNull String sdp) {
        if (!isRunning || myUid.isEmpty()) return;
        Map<String, Object> payload = new HashMap<>();
        payload.put("fromUid", myUid);
        payload.put("toUid", toUid);
        payload.put("type", type);
        payload.put("sdp", sdp.length() > 15900 ? sdp.substring(0, 15900) : sdp);
        payload.put("createdAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(VelvetLiveRepository.MAIN_LOUNGE_ID)
                .collection("signals").add(payload);
    }

    private void sendIceSignal(@NonNull String toUid, @NonNull IceCandidate candidate) {
        if (!isRunning || myUid.isEmpty()) return;
        Map<String, Object> payload = new HashMap<>();
        payload.put("fromUid", myUid);
        payload.put("toUid", toUid);
        payload.put("type", "ice");
        payload.put("candidate", candidate.sdp != null ? candidate.sdp : "");
        payload.put("sdpMid", candidate.sdpMid != null ? candidate.sdpMid : "0");
        payload.put("sdpMLineIndex", candidate.sdpMLineIndex);
        payload.put("createdAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(VelvetLiveRepository.MAIN_LOUNGE_ID)
                .collection("signals").add(payload);
    }

    private void sendByeSignal(@NonNull String toUid) {
        if (myUid.isEmpty()) return;
        Map<String, Object> payload = new HashMap<>();
        payload.put("fromUid", myUid);
        payload.put("toUid", toUid);
        payload.put("type", "bye");
        payload.put("createdAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(VelvetLiveRepository.MAIN_LOUNGE_ID)
                .collection("signals").add(payload);
    }

    private void closePeer(@NonNull String peerUid) {
        PeerConnection pc = peerConnections.remove(peerUid);
        if (pc != null) {
            try {
                pc.close();
                pc.dispose();
            } catch (Exception ignored) {
            }
        }
    }

    public void stop() {
        isRunning = false;
        if (signalListener != null) {
            signalListener.remove();
            signalListener = null;
        }
        for (String peerUid : new ArrayList<>(peerConnections.keySet())) {
            sendByeSignal(peerUid);
            closePeer(peerUid);
        }
        if (localAudioTrack != null) {
            try {
                localAudioTrack.setEnabled(false);
                localAudioTrack.dispose();
            } catch (Exception ignored) {
            }
            localAudioTrack = null;
        }
        if (localAudioSource != null) {
            try {
                localAudioSource.dispose();
            } catch (Exception ignored) {
            }
            localAudioSource = null;
        }
        configureAudioMode(false);
        notifyStatus("Tap an open seat to connect WebRTC audio");
    }

    private void configureAudioMode(boolean communication) {
        try {
            AudioManager am = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setMode(communication ? AudioManager.MODE_IN_COMMUNICATION : AudioManager.MODE_NORMAL);
                am.setSpeakerphoneOn(communication);
            }
        } catch (Exception ignored) {
        }
    }

    private void notifyStatus(@NonNull String label) {
        StatusListener l = statusListener;
        if (l == null) return;
        int connected = peerConnections.size();
        mainHandler.post(() -> l.onConnectionStateChanged(connected, label));
    }

    private static class SimpleSdpObserver implements SdpObserver {
        @Override
        public void onCreateSuccess(SessionDescription sessionDescription) {
        }

        @Override
        public void onSetSuccess() {
        }

        @Override
        public void onCreateFailure(String s) {
            Log.w(TAG, "SDP create failure: " + s);
        }

        @Override
        public void onSetFailure(String s) {
            Log.w(TAG, "SDP set failure: " + s);
        }
    }
}

package com.example.qluvx.ui.party;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.qluvx.MainActivity;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetLiveRepository;
import com.example.qluvx.model.PartyRoom;
import com.example.qluvx.model.PartySeat;
import com.example.qluvx.model.RoomMessage;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.ImageBase64Util;
import com.example.qluvx.util.MicLevelAnalyser;
import com.example.qluvx.util.SoundboardSynth;
import com.example.qluvx.util.VanityCatalog;
import com.example.qluvx.util.WebRtcVoiceEngine;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Real-Time 8-Seat Voice Party Room:
 * - Real peer-to-peer WebRTC live audio via Firestore rooms/main_lounge/signals
 * - Live Android AudioRecord RMS mic level analyser driving pulsing rose speaking ring
 * - Equipped Vanity Mall Avatar Frames on seats & animated Entrance Vehicle banner on join
 */
public class VoicePartyFragment extends Fragment {

    private VelvetLiveRepository liveRepository;
    private WebRtcVoiceEngine webRtcEngine;
    private MicLevelAnalyser micAnalyser;
    private ListenerRegistration roomListener;
    private ListenerRegistration seatsListener;
    private ListenerRegistration messagesListener;

    private final List<PartySeat> seats = new ArrayList<>();
    private final List<RoomMessage> messages = new ArrayList<>();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private LinearLayout layoutVoiceStage;
    private LinearLayout layoutMySeatControls;
    private TextView tvEntranceBanner;
    private TextView tvPartyTitle;
    private TextView tvPartyActiveCount;
    private TextView tvWebRtcStatus;
    private TextView btnThemeObsidian;
    private TextView btnThemeNeon;
    private TextView btnThemeGold;
    private TextView btnToggleMyMute;
    private ProgressBar progressMicLevel;
    private EditText etPartyChat;
    private RecyclerView rvSeats;
    private RecyclerView rvMessages;

    private SeatAdapter seatAdapter;
    private RoomChatAdapter chatAdapter;
    @Nullable
    private PartySeat myCurrentSeat = null;
    @Nullable
    private PartySeat pendingSeatToClaim = null;

    private float localMicLevel = 0f;
    private boolean localSpeakingState = false;
    private long lastSpeakingSyncMs = 0L;
    private boolean entranceSentThisVisit = false;
    private String lastShownEntranceMsgId = "";

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded()) return;
                if (granted && pendingSeatToClaim != null) {
                    PartySeat target = pendingSeatToClaim;
                    pendingSeatToClaim = null;
                    proceedClaimSeatWithWebRtc(target);
                } else {
                    pendingSeatToClaim = null;
                    Toast.makeText(requireContext(),
                            "Microphone permission is required to speak on a live WebRTC seat.",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_voice_party, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        liveRepository = new VelvetLiveRepository(requireContext());
        webRtcEngine = new WebRtcVoiceEngine(requireContext());
        micAnalyser = new MicLevelAnalyser();
        liveRepository.ensureMainLoungeExists();

        layoutVoiceStage = view.findViewById(R.id.layoutVoiceStage);
        layoutMySeatControls = view.findViewById(R.id.layoutMySeatControls);
        tvEntranceBanner = view.findViewById(R.id.tvEntranceBanner);
        tvPartyTitle = view.findViewById(R.id.tvPartyTitle);
        tvPartyActiveCount = view.findViewById(R.id.tvPartyActiveCount);
        tvWebRtcStatus = view.findViewById(R.id.tvWebRtcStatus);
        btnThemeObsidian = view.findViewById(R.id.btnThemeObsidian);
        btnThemeNeon = view.findViewById(R.id.btnThemeNeon);
        btnThemeGold = view.findViewById(R.id.btnThemeGold);
        btnToggleMyMute = view.findViewById(R.id.btnToggleMyMute);
        progressMicLevel = view.findViewById(R.id.progressMicLevel);
        etPartyChat = view.findViewById(R.id.etPartyChat);
        rvSeats = view.findViewById(R.id.rvPartySeats);
        rvMessages = view.findViewById(R.id.rvPartyMessages);

        seatAdapter = new SeatAdapter();
        rvSeats.setLayoutManager(new GridLayoutManager(requireContext(), 4));
        rvSeats.setAdapter(seatAdapter);

        chatAdapter = new RoomChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(chatAdapter);

        btnThemeObsidian.setOnClickListener(v -> switchTheme("obsidian"));
        btnThemeNeon.setOnClickListener(v -> switchTheme("neon"));
        btnThemeGold.setOnClickListener(v -> switchTheme("gold"));

        btnToggleMyMute.setOnClickListener(v -> toggleMyMute());
        view.findViewById(R.id.btnLeaveMySeat).setOnClickListener(v -> leaveMySeat());

        view.findViewById(R.id.btnSfxVibe).setOnClickListener(v -> triggerSoundboard("Vibe Chime", SoundboardSynth::playVibe));
        view.findViewById(R.id.btnSfxPulse).setOnClickListener(v -> triggerSoundboard("Pulse Drop", SoundboardSynth::playPulse));
        view.findViewById(R.id.btnSfxCheer).setOnClickListener(v -> triggerSoundboard("Cheer Spark", SoundboardSynth::playCheer));
        view.findViewById(R.id.btnSfxHype).setOnClickListener(v -> triggerSoundboard("Hype Fanfare", SoundboardSynth::playHype));

        view.findViewById(R.id.btnGiftRose).setOnClickListener(v -> sendGift("Velvet Rose", 10));
        view.findViewById(R.id.btnGiftCrown).setOnClickListener(v -> sendGift("Gold Crown", 50));
        view.findViewById(R.id.btnGiftCar).setOnClickListener(v -> sendGift("Obsidian Entrance Car", 150));

        view.findViewById(R.id.btnSendPartyChat).setOnClickListener(v -> sendChat());

        startListeners();
        announceEquippedVehicleIfNeeded();
    }

    private void announceEquippedVehicleIfNeeded() {
        if (entranceSentThisVisit) return;
        VelvetUser me = getCurrentUser();
        if (me != null && !TextUtils.isEmpty(me.getEquippedVehicle())) {
            entranceSentThisVisit = true;
            liveRepository.sendEntranceVehicle(me);
        }
    }

    private void startListeners() {
        roomListener = liveRepository.listenToPartyRoom(new VelvetLiveRepository.Callback<PartyRoom>() {
            @Override
            public void onSuccess(PartyRoom room) {
                if (!isAdded()) return;
                tvPartyTitle.setText(!TextUtils.isEmpty(room.title) ? room.title : getString(R.string.voice_room_default_title));
                applyStageTheme(room.theme);
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        seatsListener = liveRepository.listenToPartySeats(new VelvetLiveRepository.Callback<List<PartySeat>>() {
            @Override
            public void onSuccess(List<PartySeat> result) {
                if (!isAdded()) return;
                seats.clear();
                seats.addAll(result);
                updateMySeatAndWebRtcPeers();
                seatAdapter.notifyDataSetChanged();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });

        messagesListener = liveRepository.listenToRoomMessages(new VelvetLiveRepository.Callback<List<RoomMessage>>() {
            @Override
            public void onSuccess(List<RoomMessage> result) {
                if (!isAdded()) return;
                messages.clear();
                messages.addAll(result);
                chatAdapter.notifyDataSetChanged();
                if (!messages.isEmpty()) {
                    rvMessages.scrollToPosition(messages.size() - 1);
                    RoomMessage latest = messages.get(messages.size() - 1);
                    if ("entrance".equals(latest.type)
                            && !TextUtils.isEmpty(latest.vehicleId)
                            && !latest.messageId.equals(lastShownEntranceMsgId)) {
                        lastShownEntranceMsgId = latest.messageId;
                        showAnimatedEntranceBanner(latest.senderName, latest.vehicleId);
                    }
                }
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });
    }

    private void showAnimatedEntranceBanner(@NonNull String userName, @NonNull String vehicleId) {
        String bannerText = VanityCatalog.getVehicleBannerText(userName, vehicleId);
        if (bannerText.isEmpty()) return;
        tvEntranceBanner.setText(bannerText);
        tvEntranceBanner.setVisibility(View.VISIBLE);
        tvEntranceBanner.setAlpha(0f);
        tvEntranceBanner.setTranslationX(420f);
        tvEntranceBanner.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(420)
                .start();
        SoundboardSynth.playHype();

        uiHandler.removeCallbacksAndMessages("entrance_hide");
        uiHandler.postAtTime(() -> {
            if (!isAdded()) return;
            tvEntranceBanner.animate()
                    .alpha(0f)
                    .setDuration(400)
                    .withEndAction(() -> {
                        if (isAdded()) tvEntranceBanner.setVisibility(View.GONE);
                    })
                    .start();
        }, "entrance_hide", android.os.SystemClock.uptimeMillis() + 4500L);
    }

    @Nullable
    private VelvetUser getCurrentUser() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getCurrentUser();
        }
        return null;
    }

    private void updateMySeatAndWebRtcPeers() {
        VelvetUser me = getCurrentUser();
        String myUid = me != null ? me.uid : "";
        myCurrentSeat = null;
        int occupied = 0;
        Set<String> otherPeers = new HashSet<>();

        for (PartySeat s : seats) {
            if (s.isOccupied()) {
                occupied++;
                if (!myUid.isEmpty() && myUid.equals(s.userId)) {
                    myCurrentSeat = s;
                } else {
                    otherPeers.add(s.userId);
                }
            }
        }
        tvPartyActiveCount.setText(occupied + " / 8 on mic · Real WebRTC P2P Audio");

        if (myCurrentSeat != null) {
            layoutMySeatControls.setVisibility(View.VISIBLE);
            if (myCurrentSeat.muted) {
                btnToggleMyMute.setText("Muted · Tap to Unmute");
                btnToggleMyMute.setTextColor(getResources().getColor(R.color.velvet_danger, null));
            } else {
                btnToggleMyMute.setText("Mic Live (Seat " + myCurrentSeat.seatIndex + ") · Mute");
                btnToggleMyMute.setTextColor(getResources().getColor(R.color.velvet_online, null));
            }
            if (webRtcEngine.isRunning()) {
                webRtcEngine.setMuted(myCurrentSeat.muted);
                micAnalyser.setMuted(myCurrentSeat.muted);
                webRtcEngine.syncActivePeers(otherPeers);
            } else if (hasMicPermission() && !myUid.isEmpty()) {
                startWebRtcAndAnalyser(myUid, myCurrentSeat.muted, otherPeers);
            }
        } else {
            layoutMySeatControls.setVisibility(View.GONE);
            progressMicLevel.setProgress(0);
            if (webRtcEngine.isRunning()) {
                webRtcEngine.stop();
                micAnalyser.stop();
            }
        }
    }

    private boolean hasMicPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void startWebRtcAndAnalyser(@NonNull String myUid, boolean initiallyMuted, @NonNull Set<String> peers) {
        webRtcEngine.start(myUid, (connectedPeers, statusText) -> {
            if (!isAdded()) return;
            String peerSuffix = connectedPeers > 0 ? " · " + connectedPeers + " peer(s)" : "";
            tvWebRtcStatus.setText(statusText + peerSuffix);
        });
        webRtcEngine.setMuted(initiallyMuted);
        webRtcEngine.syncActivePeers(peers);

        micAnalyser.setMuted(initiallyMuted);
        micAnalyser.start((level, isSpeaking) -> {
            if (!isAdded()) return;
            localMicLevel = level;
            progressMicLevel.setProgress(Math.round(level * 100f));

            long now = System.currentTimeMillis();
            if (myCurrentSeat != null && !myCurrentSeat.muted
                    && isSpeaking != localSpeakingState
                    && (now - lastSpeakingSyncMs) > 550L) {
                localSpeakingState = isSpeaking;
                lastSpeakingSyncMs = now;
                liveRepository.updateSeatSpeakingState(myCurrentSeat.seatIndex, isSpeaking);
            }
            seatAdapter.notifyDataSetChanged();
        });
    }

    private void toggleMyMute() {
        if (myCurrentSeat == null) return;
        boolean nextMute = !myCurrentSeat.muted;
        webRtcEngine.setMuted(nextMute);
        micAnalyser.setMuted(nextMute);
        liveRepository.toggleMuteSeat(myCurrentSeat.seatIndex, nextMute, new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void leaveMySeat() {
        if (myCurrentSeat == null) return;
        int idx = myCurrentSeat.seatIndex;
        webRtcEngine.stop();
        micAnalyser.stop();
        liveRepository.leaveSeat(idx, new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (isAdded()) Toast.makeText(requireContext(), "Stepped down from WebRTC mic", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void switchTheme(@NonNull String theme) {
        applyStageTheme(theme);
        liveRepository.updateRoomTheme(theme, new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyStageTheme(@Nullable String theme) {
        String safe = theme != null ? theme : "obsidian";
        if ("neon".equals(safe)) {
            layoutVoiceStage.setBackgroundResource(R.drawable.bg_velvet_stage_neon);
        } else if ("gold".equals(safe)) {
            layoutVoiceStage.setBackgroundResource(R.drawable.bg_velvet_stage_gold);
        } else {
            layoutVoiceStage.setBackgroundResource(R.drawable.bg_velvet_stage_obsidian);
        }
        btnThemeObsidian.setBackgroundResource("obsidian".equals(safe) ? R.drawable.bg_velvet_rose_btn : R.drawable.bg_velvet_glass_pill);
        btnThemeNeon.setBackgroundResource("neon".equals(safe) ? R.drawable.bg_velvet_rose_btn : R.drawable.bg_velvet_glass_pill);
        btnThemeGold.setBackgroundResource("gold".equals(safe) ? R.drawable.bg_velvet_gold_pill : R.drawable.bg_velvet_glass_pill);
    }

    private void onSeatTapped(@NonNull PartySeat seat) {
        VelvetUser me = getCurrentUser();
        if (me == null) {
            Toast.makeText(requireContext(), "Loading profile...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (seat.isOccupied()) {
            if (me.uid.equals(seat.userId)) {
                toggleMyMute();
            } else {
                String frameTag = VanityCatalog.getFrameLabel(seat.frameId);
                String extra = frameTag.isEmpty() ? "" : " · " + frameTag;
                Toast.makeText(requireContext(),
                        seat.displayName + " (" + seat.pronouns + ")" + extra,
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if (!hasMicPermission()) {
            pendingSeatToClaim = seat;
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        } else {
            proceedClaimSeatWithWebRtc(seat);
        }
    }

    private void proceedClaimSeatWithWebRtc(@NonNull PartySeat seat) {
        VelvetUser me = getCurrentUser();
        if (me == null) return;
        Integer prevIndex = myCurrentSeat != null ? myCurrentSeat.seatIndex : null;
        liveRepository.claimSeat(seat.seatIndex, me, prevIndex, new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (!isAdded()) return;
                SoundboardSynth.playVibe();
                Set<String> otherPeers = new HashSet<>();
                for (PartySeat s : seats) {
                    if (s.isOccupied() && !me.uid.equals(s.userId)) {
                        otherPeers.add(s.userId);
                    }
                }
                startWebRtcAndAnalyser(me.uid, false, otherPeers);
                Toast.makeText(requireContext(), "Live on Seat " + seat.seatIndex + " (WebRTC Audio)", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void triggerSoundboard(@NonNull String label, @NonNull Runnable synthAction) {
        synthAction.run();
        VelvetUser me = getCurrentUser();
        if (me != null) {
            liveRepository.sendRoomMessage(me.displayName, "played " + label + " on the soundboard", "system",
                    new VelvetLiveRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                        }

                        @Override
                        public void onError(@NonNull String message) {
                        }
                    });
        }
    }

    private void sendGift(@NonNull String giftName, long cost) {
        VelvetUser me = getCurrentUser();
        if (me == null) return;
        liveRepository.sendRoomGift(me, giftName, cost, new VelvetLiveRepository.Callback<Long>() {
            @Override
            public void onSuccess(Long remainingCoins) {
                if (!isAdded()) return;
                SoundboardSynth.playCheer();
                Toast.makeText(requireContext(), "Sent " + giftName + "! (" + remainingCoins + " coins left)", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendChat() {
        VelvetUser me = getCurrentUser();
        if (me == null) return;
        String text = etPartyChat.getText().toString().trim();
        if (text.isEmpty()) return;
        etPartyChat.setText("");
        liveRepository.sendRoomMessage(me.displayName, text, "chat", new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        uiHandler.removeCallbacksAndMessages(null);
        if (roomListener != null) roomListener.remove();
        if (seatsListener != null) seatsListener.remove();
        if (messagesListener != null) messagesListener.remove();
        if (micAnalyser != null) micAnalyser.stop();
        if (webRtcEngine != null) webRtcEngine.stop();
    }

    private class SeatAdapter extends RecyclerView.Adapter<SeatAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_party_seat, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            PartySeat seat = seats.get(position);
            VelvetUser me = getCurrentUser();
            boolean isMeSeat = me != null && me.uid.equals(seat.userId);

            if (seat.isOccupied()) {
                h.tvPlus.setVisibility(View.GONE);
                h.ivAvatar.setVisibility(View.VISIBLE);
                ImageBase64Util.loadProfileImage(h.ivAvatar, seat.photoBase64, seat.displayName, true);

                boolean activelyTalking = !seat.muted && (seat.speaking || (isMeSeat && localSpeakingState));
                int customFrame = VanityCatalog.getFrameDrawable(seat.frameId);
                if (activelyTalking) {
                    h.frameRing.setBackgroundResource(R.drawable.bg_velvet_seat_speaking);
                    float pulseScale = isMeSeat ? (1.03f + Math.min(0.10f, localMicLevel * 0.14f)) : 1.07f;
                    h.frameRing.setScaleX(pulseScale);
                    h.frameRing.setScaleY(pulseScale);
                } else {
                    h.frameRing.setScaleX(1.0f);
                    h.frameRing.setScaleY(1.0f);
                    h.frameRing.setBackgroundResource(customFrame != 0
                            ? customFrame
                            : R.drawable.bg_velvet_seat_open);
                }

                h.tvMuteBadge.setVisibility(seat.muted ? View.VISIBLE : View.GONE);
                h.tvLabel.setText(seat.displayName);
                h.tvSub.setText(seat.muted
                        ? "Muted"
                        : (activelyTalking ? "● Speaking" : (!TextUtils.isEmpty(seat.pronouns) ? seat.pronouns : "Live")));
            } else {
                h.frameRing.setScaleX(1.0f);
                h.frameRing.setScaleY(1.0f);
                h.ivAvatar.setVisibility(View.GONE);
                h.tvPlus.setVisibility(View.VISIBLE);
                h.tvMuteBadge.setVisibility(View.GONE);
                h.frameRing.setBackgroundResource(R.drawable.bg_velvet_seat_open);
                h.tvLabel.setText("Seat " + seat.seatIndex);
                h.tvSub.setText(R.string.voice_seat_open);
            }
            h.itemView.setOnClickListener(v -> onSeatTapped(seat));
        }

        @Override
        public int getItemCount() {
            return seats.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final FrameLayout frameRing;
            final ImageView ivAvatar;
            final TextView tvPlus;
            final TextView tvMuteBadge;
            final TextView tvLabel;
            final TextView tvSub;

            Holder(@NonNull View itemView) {
                super(itemView);
                frameRing = itemView.findViewById(R.id.frameSeatRing);
                ivAvatar = itemView.findViewById(R.id.ivSeatAvatar);
                tvPlus = itemView.findViewById(R.id.tvSeatPlus);
                tvMuteBadge = itemView.findViewById(R.id.tvSeatMuteBadge);
                tvLabel = itemView.findViewById(R.id.tvSeatLabel);
                tvSub = itemView.findViewById(R.id.tvSeatSub);
            }
        }
    }

    private class RoomChatAdapter extends RecyclerView.Adapter<RoomChatAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView tv = new TextView(parent.getContext());
            int padH = (int) (12 * parent.getResources().getDisplayMetrics().density);
            int padV = (int) (7 * parent.getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (6 * parent.getResources().getDisplayMetrics().density);
            tv.setLayoutParams(lp);
            tv.setPadding(padH, padV, padH, padV);
            tv.setTextSize(12.5f);
            return new Holder(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            RoomMessage m = messages.get(position);
            if ("entrance".equals(m.type)) {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_entrance_banner);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_gold, null));
                String text = VanityCatalog.getVehicleBannerText(m.senderName, m.vehicleId);
                h.tv.setText(!text.isEmpty() ? text : "♛ " + m.senderName + " " + m.text);
            } else if ("gift".equals(m.type)) {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_gold_pill);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_gold, null));
                h.tv.setText("★ " + m.senderName + " " + m.text);
            } else if ("system".equals(m.type)) {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_glass_pill);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_rose_light, null));
                h.tv.setText("♪ " + m.senderName + " " + m.text);
            } else {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_glass);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
                h.tv.setText(m.senderName + ": " + m.text);
            }
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView tv;

            Holder(@NonNull TextView tv) {
                super(tv);
                this.tv = tv;
            }
        }
    }
}

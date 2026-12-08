package com.example.qluvx.ui.chat;

import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetLiveRepository;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.DirectMessage;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.ImageBase64Util;
import com.example.qluvx.util.VanityCatalog;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Real-time 1-on-1 Chat Activity with Equipped Vanity Mall Chat Bubbles & 5-Second Disappearing Photos.
 */
public class ChatRoomActivity extends AppCompatActivity {

    public static final String EXTRA_MATCH_ID = "extra_match_id";
    public static final String EXTRA_PEER_UID = "extra_peer_uid";
    public static final String EXTRA_PEER_NAME = "extra_peer_name";

    private VelvetLiveRepository liveRepository;
    private VelvetRepository userRepository;
    private ListenerRegistration messagesListener;

    private String matchId = "";
    private String peerUid = "";
    private String peerName = "Velvet Match";
    private String myUid = "";
    private String myDisplayName = "Member";
    private String myEquippedBubble = "";
    private List<String> memberUids = new ArrayList<>();

    private final List<DirectMessage> messages = new ArrayList<>();
    private RecyclerView rvMessages;
    private EditText etChatInput;
    private LinearLayout layoutPhotoViewerOverlay;
    private ImageView ivDisappearingFull;
    private TextView tvViewerCountdown;
    private ProgressBar progressDisappearingTimer;
    private CountDownTimer activeTimer;
    private MessageAdapter adapter;

    private final ActivityResultLauncher<PickVisualMediaRequest> disappearingPhotoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::handlePickedDisappearingPhoto);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat_room);

        liveRepository = new VelvetLiveRepository(this);
        userRepository = new VelvetRepository(this);

        String uid = userRepository.getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }
        myUid = uid;
        matchId = getIntent().getStringExtra(EXTRA_MATCH_ID);
        peerUid = getIntent().getStringExtra(EXTRA_PEER_UID);
        String nameExtra = getIntent().getStringExtra(EXTRA_PEER_NAME);
        if (!TextUtils.isEmpty(nameExtra)) peerName = nameExtra;
        if (TextUtils.isEmpty(matchId) || TextUtils.isEmpty(peerUid)) {
            finish();
            return;
        }

        memberUids = new ArrayList<>(Arrays.asList(myUid, peerUid));
        Collections.sort(memberUids);

        ((TextView) findViewById(R.id.tvChatPeerName)).setText(peerName);
        findViewById(R.id.btnBackChat).setOnClickListener(v -> finish());

        rvMessages = findViewById(R.id.rvDirectMessages);
        etChatInput = findViewById(R.id.etChatInput);
        layoutPhotoViewerOverlay = findViewById(R.id.layoutPhotoViewerOverlay);
        ivDisappearingFull = findViewById(R.id.ivDisappearingFull);
        tvViewerCountdown = findViewById(R.id.tvViewerCountdown);
        progressDisappearingTimer = findViewById(R.id.progressDisappearingTimer);

        adapter = new MessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(adapter);

        findViewById(R.id.btnSendText).setOnClickListener(v -> sendCurrentInput());
        findViewById(R.id.btnSendDisappearingPhoto).setOnClickListener(v ->
                disappearingPhotoPicker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        findViewById(R.id.btnClosePhotoViewer).setOnClickListener(v -> closePhotoViewer());

        setupIcebreaker(R.id.chipIce1);
        setupIcebreaker(R.id.chipIce2);
        setupIcebreaker(R.id.chipIce3);

        userRepository.getUserById(myUid, new VelvetRepository.Callback<VelvetUser>() {
            @Override
            public void onSuccess(VelvetUser result) {
                if (result != null) {
                    if (!TextUtils.isEmpty(result.displayName)) myDisplayName = result.displayName;
                    myEquippedBubble = result.getEquippedBubble();
                }
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        messagesListener = liveRepository.listenToDirectMessages(matchId, new VelvetLiveRepository.Callback<List<DirectMessage>>() {
            @Override
            public void onSuccess(List<DirectMessage> result) {
                messages.clear();
                messages.addAll(result);
                adapter.notifyDataSetChanged();
                if (!messages.isEmpty()) {
                    rvMessages.scrollToPosition(messages.size() - 1);
                }
            }

            @Override
            public void onError(@NonNull String message) {
                Toast.makeText(ChatRoomActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupIcebreaker(int viewId) {
        TextView chip = findViewById(viewId);
        chip.setOnClickListener(v -> {
            etChatInput.setText(chip.getText().toString());
            sendCurrentInput();
        });
    }

    private void sendCurrentInput() {
        String text = etChatInput.getText().toString().trim();
        if (text.isEmpty()) return;
        etChatInput.setText("");
        liveRepository.sendTextMessage(matchId, memberUids, myDisplayName, text, myEquippedBubble,
                new VelvetLiveRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        Toast.makeText(ChatRoomActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void handlePickedDisappearingPhoto(Uri uri) {
        if (uri == null) return;
        Toast.makeText(this, "Compressing 5s disappearing photo...", Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            String base64 = ImageBase64Util.uriToCompressedBase64(this, uri);
            runOnUiThread(() -> {
                if (TextUtils.isEmpty(base64)) {
                    Toast.makeText(this, "Could not compress selected image.", Toast.LENGTH_SHORT).show();
                    return;
                }
                liveRepository.sendDisappearingPhoto(matchId, memberUids, myDisplayName, base64, new VelvetLiveRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(ChatRoomActivity.this, "5s disappearing photo sent!", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        Toast.makeText(ChatRoomActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });
    }

    private void openDisappearingPhoto(@NonNull DirectMessage msg) {
        if (msg.expired || TextUtils.isEmpty(msg.photoBase64)) {
            Toast.makeText(this, R.string.chat_photo_expired, Toast.LENGTH_SHORT).show();
            return;
        }
        byte[] bytes = ImageBase64Util.decodeBase64(msg.photoBase64);
        if (bytes == null || bytes.length == 0) {
            Toast.makeText(this, R.string.chat_photo_expired, Toast.LENGTH_SHORT).show();
            return;
        }

        liveRepository.expireDisappearingPhoto(matchId, msg.messageId, new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        Glide.with(this).load(bytes).fitCenter().into(ivDisappearingFull);
        layoutPhotoViewerOverlay.setVisibility(View.VISIBLE);
        progressDisappearingTimer.setProgress(100);

        if (activeTimer != null) activeTimer.cancel();
        activeTimer = new CountDownTimer(5000, 50) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsLeft = (int) Math.ceil(millisUntilFinished / 1000.0);
                tvViewerCountdown.setText("Disappearing in " + secondsLeft + "s...");
                progressDisappearingTimer.setProgress((int) ((millisUntilFinished * 100L) / 5000L));
            }

            @Override
            public void onFinish() {
                closePhotoViewer();
            }
        }.start();
    }

    private void closePhotoViewer() {
        if (activeTimer != null) {
            activeTimer.cancel();
            activeTimer = null;
        }
        ivDisappearingFull.setImageDrawable(null);
        layoutPhotoViewerOverlay.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messagesListener != null) messagesListener.remove();
        if (activeTimer != null) activeTimer.cancel();
    }

    private class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_message, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DirectMessage msg = messages.get(position);
            boolean isMe = myUid.equals(msg.senderId);
            h.container.setGravity(isMe ? Gravity.END : Gravity.START);
            h.tvSender.setText(isMe ? "You" : msg.senderName);
            h.tvSender.setVisibility(isMe ? View.GONE : View.VISIBLE);

            if ("disappearing".equals(msg.type)) {
                h.bubble.setBackgroundResource(msg.expired
                        ? R.drawable.bg_velvet_bubble_other
                        : R.drawable.bg_velvet_disappearing_card);
                h.tvBadge.setVisibility(View.VISIBLE);
                if (msg.expired) {
                    h.tvBody.setText("5-Second Photo");
                    h.tvBadge.setText(R.string.chat_photo_expired);
                    h.tvBadge.setTextColor(getResources().getColor(R.color.velvet_text_muted, null));
                    h.bubble.setOnClickListener(null);
                } else {
                    h.tvBody.setText("Disappearing Photo (5s)");
                    h.tvBadge.setText(R.string.chat_photo_tap_view);
                    h.tvBadge.setTextColor(getResources().getColor(R.color.velvet_rose_light, null));
                    h.bubble.setOnClickListener(v -> openDisappearingPhoto(msg));
                }
            } else {
                h.bubble.setBackgroundResource(VanityCatalog.getBubbleDrawable(msg.bubbleId, isMe));
                h.tvBody.setText(msg.text);
                h.tvBadge.setVisibility(View.GONE);
                h.bubble.setOnClickListener(null);
            }
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final LinearLayout container;
            final LinearLayout bubble;
            final TextView tvSender;
            final TextView tvBody;
            final TextView tvBadge;

            Holder(@NonNull View itemView) {
                super(itemView);
                container = itemView.findViewById(R.id.layoutMsgContainer);
                bubble = itemView.findViewById(R.id.layoutBubble);
                tvSender = itemView.findViewById(R.id.tvMsgSender);
                tvBody = itemView.findViewById(R.id.tvMsgBody);
                tvBadge = itemView.findViewById(R.id.tvDisappearingBadge);
            }
        }
    }
}

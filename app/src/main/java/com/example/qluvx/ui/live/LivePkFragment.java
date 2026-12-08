package com.example.qluvx.ui.live;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.qluvx.MainActivity;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetLiveRepository;
import com.example.qluvx.model.PkBattle;
import com.example.qluvx.model.PkComment;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.ImageBase64Util;
import com.example.qluvx.util.SoundboardSynth;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Real-Time Split-Screen Live PK Arena backed by Firestore pk_battles/active.
 */
public class LivePkFragment extends Fragment {

    private VelvetLiveRepository liveRepository;
    private ListenerRegistration battleListener;
    private ListenerRegistration commentsListener;

    private final List<PkComment> comments = new ArrayList<>();
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private long roundEndsAtMs = 0L;

    private TextView tvPkTimer;
    private TextView btnPkNewRound;
    private TextView tvPkLeftScoreLabel;
    private TextView tvPkRightScoreLabel;
    private View barPkLeft;
    private View barPkRight;
    private ImageView ivPkLeftHost;
    private ImageView ivPkRightHost;
    private TextView tvPkLeftName;
    private TextView tvPkLeftTag;
    private TextView tvPkRightName;
    private TextView tvPkRightTag;
    private TextView tvPkLastBooster;
    private RecyclerView rvPkComments;
    private EditText etPkComment;
    private PkCommentAdapter commentAdapter;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!isAdded()) return;
            long remainingMs = Math.max(0L, roundEndsAtMs - System.currentTimeMillis());
            long totalSec = remainingMs / 1000L;
            long mins = totalSec / 60L;
            long secs = totalSec % 60L;
            tvPkTimer.setText(String.format(Locale.US, "%02d:%02d", mins, secs));
            btnPkNewRound.setVisibility(remainingMs == 0L && roundEndsAtMs > 0L ? View.VISIBLE : View.GONE);
            timerHandler.postDelayed(this, 1000L);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_live_pk, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        liveRepository = new VelvetLiveRepository(requireContext());
        liveRepository.ensurePkBattleExists();

        tvPkTimer = view.findViewById(R.id.tvPkTimer);
        btnPkNewRound = view.findViewById(R.id.btnPkNewRound);
        tvPkLeftScoreLabel = view.findViewById(R.id.tvPkLeftScoreLabel);
        tvPkRightScoreLabel = view.findViewById(R.id.tvPkRightScoreLabel);
        barPkLeft = view.findViewById(R.id.barPkLeft);
        barPkRight = view.findViewById(R.id.barPkRight);
        ivPkLeftHost = view.findViewById(R.id.ivPkLeftHost);
        ivPkRightHost = view.findViewById(R.id.ivPkRightHost);
        tvPkLeftName = view.findViewById(R.id.tvPkLeftName);
        tvPkLeftTag = view.findViewById(R.id.tvPkLeftTag);
        tvPkRightName = view.findViewById(R.id.tvPkRightName);
        tvPkRightTag = view.findViewById(R.id.tvPkRightTag);
        tvPkLastBooster = view.findViewById(R.id.tvPkLastBooster);
        rvPkComments = view.findViewById(R.id.rvPkComments);
        etPkComment = view.findViewById(R.id.etPkComment);

        commentAdapter = new PkCommentAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rvPkComments.setLayoutManager(lm);
        rvPkComments.setAdapter(commentAdapter);

        ImageBase64Util.loadProfileImage(ivPkLeftHost, "", "Nova", true);
        ImageBase64Util.loadProfileImage(ivPkRightHost, "", "Kai", true);

        view.findViewById(R.id.btnBoostLeft).setOnClickListener(v -> triggerBoost("left"));
        view.findViewById(R.id.btnBoostRight).setOnClickListener(v -> triggerBoost("right"));
        view.findViewById(R.id.btnSendPkComment).setOnClickListener(v -> sendComment());
        btnPkNewRound.setOnClickListener(v -> liveRepository.startNextPkRound(new VelvetLiveRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (isAdded()) Toast.makeText(requireContext(), "New 3-minute PK round started!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        }));

        startListeners();
        timerHandler.post(timerTick);
    }

    private void startListeners() {
        battleListener = liveRepository.listenToPkBattle(new VelvetLiveRepository.Callback<PkBattle>() {
            @Override
            public void onSuccess(PkBattle battle) {
                if (!isAdded()) return;
                tvPkLeftName.setText(battle.leftHostName);
                tvPkLeftTag.setText(battle.leftHostTag);
                tvPkRightName.setText(battle.rightHostName);
                tvPkRightTag.setText(battle.rightHostTag);
                tvPkLeftScoreLabel.setText(battle.leftHostName + " · " + battle.leftScore + " pts");
                tvPkRightScoreLabel.setText(battle.rightScore + " pts · " + battle.rightHostName);

                roundEndsAtMs = battle.roundEndsAtMs;

                long total = battle.leftScore + battle.rightScore;
                float leftWeight = total == 0 ? 50f : Math.max(10f, Math.min(90f, (battle.leftScore * 100f) / total));
                float rightWeight = 100f - leftWeight;
                ((LinearLayout.LayoutParams) barPkLeft.getLayoutParams()).weight = leftWeight;
                ((LinearLayout.LayoutParams) barPkRight.getLayoutParams()).weight = rightWeight;
                barPkLeft.requestLayout();
                barPkRight.requestLayout();

                if (!TextUtils.isEmpty(battle.lastBoosterName)) {
                    String host = "left".equals(battle.lastBoostSide) ? battle.leftHostName : battle.rightHostName;
                    tvPkLastBooster.setText("★ " + battle.lastBoosterName + " boosted " + host + " +100 pts!");
                }
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });

        commentsListener = liveRepository.listenToPkComments(new VelvetLiveRepository.Callback<List<PkComment>>() {
            @Override
            public void onSuccess(List<PkComment> result) {
                if (!isAdded()) return;
                comments.clear();
                comments.addAll(result);
                commentAdapter.notifyDataSetChanged();
                if (!comments.isEmpty()) {
                    rvPkComments.scrollToPosition(comments.size() - 1);
                }
            }

            @Override
            public void onError(@NonNull String message) {
                // Non-fatal
            }
        });
    }

    @Nullable
    private VelvetUser getCurrentUser() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getCurrentUser();
        }
        return null;
    }

    private void triggerBoost(@NonNull String side) {
        VelvetUser me = getCurrentUser();
        if (me == null) return;
        liveRepository.boostPkHost(me, side, new VelvetLiveRepository.Callback<Long>() {
            @Override
            public void onSuccess(Long remainingCoins) {
                if (!isAdded()) return;
                SoundboardSynth.playHype();
                Toast.makeText(requireContext(), "+100 Boost sent! (" + remainingCoins + " coins left)", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendComment() {
        VelvetUser me = getCurrentUser();
        if (me == null) return;
        String text = etPkComment.getText().toString().trim();
        if (text.isEmpty()) return;
        etPkComment.setText("");
        liveRepository.sendPkComment(me.displayName, text, new VelvetLiveRepository.Callback<Void>() {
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
        timerHandler.removeCallbacks(timerTick);
        if (battleListener != null) battleListener.remove();
        if (commentsListener != null) commentsListener.remove();
    }

    private class PkCommentAdapter extends RecyclerView.Adapter<PkCommentAdapter.Holder> {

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
            PkComment c = comments.get(position);
            if (!TextUtils.isEmpty(c.boostSide)) {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_gold_pill);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_gold, null));
                h.tv.setText("★ " + c.senderName + " " + c.text);
            } else {
                h.tv.setBackgroundResource(R.drawable.bg_velvet_glass);
                h.tv.setTextColor(getResources().getColor(R.color.velvet_text_primary, null));
                h.tv.setText(c.senderName + ": " + c.text);
            }
        }

        @Override
        public int getItemCount() {
            return comments.size();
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

package com.example.qluvx.ui.chat;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.qluvx.R;
import com.example.qluvx.data.VelvetLiveRepository;
import com.example.qluvx.data.VelvetRepository;
import com.example.qluvx.model.MatchThread;
import com.example.qluvx.model.VelvetUser;
import com.example.qluvx.util.ImageBase64Util;
import com.example.qluvx.util.VanityCatalog;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Velvet Mutual Matches & 1-on-1 Chat Directory (renders peers' equipped Avatar Frames).
 */
public class ChatsFragment extends Fragment {

    private VelvetLiveRepository liveRepository;
    private VelvetRepository userRepository;
    private ListenerRegistration matchesListener;

    private final List<MatchThread> threads = new ArrayList<>();
    private final Map<String, String> peerPhotoCache = new HashMap<>();
    private final Map<String, String> peerFrameCache = new HashMap<>();

    private RecyclerView rvThreads;
    private LinearLayout layoutEmpty;
    private ProgressBar progressChats;
    private MatchThreadAdapter adapter;
    private String myUid = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        liveRepository = new VelvetLiveRepository(requireContext());
        userRepository = new VelvetRepository(requireContext());
        String uid = userRepository.getCurrentUid();
        myUid = uid != null ? uid : "";

        rvThreads = view.findViewById(R.id.rvMatchThreads);
        layoutEmpty = view.findViewById(R.id.layoutChatsEmpty);
        progressChats = view.findViewById(R.id.progressChats);

        adapter = new MatchThreadAdapter();
        rvThreads.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvThreads.setAdapter(adapter);

        matchesListener = liveRepository.listenToMatches(new VelvetLiveRepository.Callback<List<MatchThread>>() {
            @Override
            public void onSuccess(List<MatchThread> result) {
                if (!isAdded()) return;
                progressChats.setVisibility(View.GONE);
                threads.clear();
                threads.addAll(result);
                adapter.notifyDataSetChanged();
                layoutEmpty.setVisibility(threads.isEmpty() ? View.VISIBLE : View.GONE);
                prefetchPeerDetails(result);
            }

            @Override
            public void onError(@NonNull String message) {
                if (!isAdded()) return;
                progressChats.setVisibility(View.GONE);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void prefetchPeerDetails(@NonNull List<MatchThread> list) {
        for (MatchThread t : list) {
            String peerUid = t.getPeerUid(myUid);
            if (!peerUid.isEmpty() && !peerPhotoCache.containsKey(peerUid)) {
                peerPhotoCache.put(peerUid, "");
                userRepository.getUserById(peerUid, new VelvetRepository.Callback<VelvetUser>() {
                    @Override
                    public void onSuccess(VelvetUser u) {
                        if (!isAdded() || u == null) return;
                        peerPhotoCache.put(peerUid, u.photoBase64 != null ? u.photoBase64 : "");
                        peerFrameCache.put(peerUid, u.getEquippedFrame());
                        adapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onError(@NonNull String message) {
                    }
                });
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (matchesListener != null) matchesListener.remove();
    }

    private class MatchThreadAdapter extends RecyclerView.Adapter<MatchThreadAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_thread, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            MatchThread thread = threads.get(position);
            String peerUid = thread.getPeerUid(myUid);
            String peerName = thread.getPeerName(myUid);
            h.tvName.setText(peerName);
            h.tvLastMessage.setText(thread.lastMessage != null && !thread.lastMessage.isEmpty()
                    ? thread.lastMessage : "Start chatting");
            ImageBase64Util.loadProfileImage(h.ivAvatar, peerPhotoCache.get(peerUid), peerName, true);

            int frameRes = VanityCatalog.getFrameDrawable(peerFrameCache.get(peerUid));
            h.frameRing.setBackgroundResource(frameRes != 0 ? frameRes : 0);

            h.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), ChatRoomActivity.class);
                intent.putExtra(ChatRoomActivity.EXTRA_MATCH_ID, thread.matchId);
                intent.putExtra(ChatRoomActivity.EXTRA_PEER_UID, peerUid);
                intent.putExtra(ChatRoomActivity.EXTRA_PEER_NAME, peerName);
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return threads.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final FrameLayout frameRing;
            final ImageView ivAvatar;
            final TextView tvName;
            final TextView tvLastMessage;

            Holder(@NonNull View itemView) {
                super(itemView);
                frameRing = itemView.findViewById(R.id.frameThreadAvatarRing);
                ivAvatar = itemView.findViewById(R.id.ivThreadAvatar);
                tvName = itemView.findViewById(R.id.tvThreadName);
                tvLastMessage = itemView.findViewById(R.id.tvThreadLastMessage);
            }
        }
    }
}

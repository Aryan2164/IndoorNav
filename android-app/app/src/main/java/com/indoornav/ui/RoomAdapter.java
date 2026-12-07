package com.indoornav.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.indoornav.R;
import com.indoornav.model.Room;

import java.util.ArrayList;
import java.util.List;

public class RoomAdapter extends RecyclerView.Adapter<RoomAdapter.RoomViewHolder> {

    public interface OnRoomClickListener {
        void onRoomNavigate(Room room);
    }

    private List<Room> rooms = new ArrayList<>();
    private final OnRoomClickListener listener;

    public RoomAdapter(OnRoomClickListener listener) {
        this.listener = listener;
    }

    public void setRooms(List<Room> rooms) {
        this.rooms = rooms != null ? rooms : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RoomViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_room, parent, false);
        return new RoomViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RoomViewHolder holder, int position) {
        Room r = rooms.get(position);
        holder.tvRoomNumber.setText(r.getRoomNumber());
        holder.tvRoomType.setText(r.getRoomType());
        holder.tvRoomName.setText(r.getRoomName());
        String description = r.getDescription();
        holder.tvRoomDesc.setText(description);
        holder.tvRoomDesc.setVisibility(description == null || description.trim().isEmpty() ? View.GONE : View.VISIBLE);

        holder.btnNavigate.setOnClickListener(v -> {
            if (listener != null) listener.onRoomNavigate(r);
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onRoomNavigate(r);
        });
    }

    @Override
    public int getItemCount() {
        return rooms.size();
    }

    static class RoomViewHolder extends RecyclerView.ViewHolder {
        final TextView tvRoomNumber, tvRoomType, tvRoomName, tvRoomDesc;
        final Button btnNavigate;

        RoomViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoomNumber = itemView.findViewById(R.id.itemRoomNumber);
            tvRoomType = itemView.findViewById(R.id.itemRoomType);
            tvRoomName = itemView.findViewById(R.id.itemRoomName);
            tvRoomDesc = itemView.findViewById(R.id.itemRoomDesc);
            btnNavigate = itemView.findViewById(R.id.itemBtnNavigate);
        }
    }
}

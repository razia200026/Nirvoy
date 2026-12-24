package com.example.safetyapp.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;
import com.example.safetyapp.helper.Names;
import com.example.safetyapp.helper.PhoneNumbers;
import com.example.safetyapp.helper.Times;
import com.example.safetyapp.sos.SosStore;

import java.util.Objects;

class ContactsAdapter extends ListAdapter<Contact, ContactsAdapter.Holder> {

    interface Actions {
        void test(Contact contact);

        void edit(Contact contact);

        void delete(Contact contact);
    }

    private static final DiffUtil.ItemCallback<Contact> CHANGES = new DiffUtil.ItemCallback<Contact>() {
        @Override
        public boolean areItemsTheSame(@NonNull Contact a, @NonNull Contact b) {
            return Objects.equals(a.getId(), b.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Contact a, @NonNull Contact b) {
            return a.getName().equals(b.getName()) && a.getPhone().equals(b.getPhone());
        }
    };

    private final Actions actions;

    ContactsAdapter(Actions actions) {
        super(CHANGES);
        this.actions = actions;
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView initial = itemView.findViewById(R.id.tv_contact_initial);
        final TextView name = itemView.findViewById(R.id.tv_contact_name);
        final TextView phone = itemView.findViewById(R.id.tv_contact_phone);
        final TextView tested = itemView.findViewById(R.id.tv_contact_tested);
        final View test = itemView.findViewById(R.id.btn_contact_test);
        final View more = itemView.findViewById(R.id.btn_contact_more);

        Holder(View view) {
            super(view);
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_contact, parent, false);
        if (WindowSize.isNarrowerThan(330, parent.getContext())) { // The text needs the room below the initial too.
            View test = view.findViewById(R.id.group_contact_test);
            ((ViewGroup.MarginLayoutParams) test.getLayoutParams()).setMarginStart(0);
        }
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Contact contact = getItem(position);
        Context context = holder.itemView.getContext();
        String name = contact.getName();
        holder.initial.setText(Names.initial(name));
        holder.name.setText(name);
        holder.phone.setText(PhoneNumbers.pretty(context, contact.getPhone()));
        long testedAt = SosStore.get(context).testedAt(contact.getPhone());
        holder.tested.setText(testedAt == 0 ? context.getString(R.string.contact_not_tested)
                : context.getString(R.string.contact_tested, Times.date(context, testedAt)));
        holder.tested.setCompoundDrawablesRelativeWithIntrinsicBounds(
                testedAt == 0 ? 0 : R.drawable.icon_tested, 0, 0, 0);
        holder.test.setOnClickListener(v -> actions.test(contact));
        holder.more.setContentDescription(context.getString(R.string.contact_more, name));
        holder.more.setOnClickListener(v -> showMenu(v, contact));
    }

    private void showMenu(View anchor, Contact contact) {
        PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
        menu.inflate(R.menu.contact_menu);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_edit) actions.edit(contact);
            else actions.delete(contact);
            return true;
        });
        menu.show();
    }
}

package seyran.meliqyan.agromind;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileFragment extends Fragment {

    private SharedViewModel viewModel;
    private TextView tvProfileTitle, tvProfileName, tvUserEmail;
    private TextView tvStatPlants, tvStatLocations;
    private TextView tvLabelPlants, tvLabelLocations;
    private Button btnEditProfile, btnLanguage, btnPrivacy, btnChangePassword, btnLogout, btnDeleteAccount;
    private MaterialSwitch swDarkMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        viewModel = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        // Initialize Views
        tvProfileTitle = view.findViewById(R.id.tvProfileTitle);
        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvUserEmail = view.findViewById(R.id.tvUserEmail);
        
        tvStatPlants = view.findViewById(R.id.tvStatPlants);
        tvStatLocations = view.findViewById(R.id.tvStatLocations);
        
        tvLabelPlants = view.findViewById(R.id.tvLabelPlants);
        tvLabelLocations = view.findViewById(R.id.tvLabelLocations);

        swDarkMode = view.findViewById(R.id.swDarkMode);
        
        btnEditProfile = view.findViewById(R.id.btnEditProfile);
        btnLanguage = view.findViewById(R.id.btnLanguage);
        btnPrivacy = view.findViewById(R.id.btnPrivacy);
        btnChangePassword = view.findViewById(R.id.btnChangePassword);
        btnLogout = view.findViewById(R.id.btnLogout);
        btnDeleteAccount = view.findViewById(R.id.btnDeleteAccount);

        setupUserProfile();
        setupMenuActions();
        setupDarkMode();
        setupStats();

        return view;
    }

    private void setupUserProfile() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            tvUserEmail.setText(user.isAnonymous() ? "Guest Mode" : user.getEmail());
        }

        viewModel.getUserName().observe(getViewLifecycleOwner(), name -> {
            if (name != null && !name.isEmpty()) {
                tvProfileName.setText(name);
            } else {
                tvProfileName.setText("No Name Set");
            }
        });
    }

    private void setupStats() {
        viewModel.getSavedPlants().observe(getViewLifecycleOwner(), plants -> {
            tvStatPlants.setText(String.valueOf(plants != null ? plants.size() : 0));
        });
        
        viewModel.getLocations().observe(getViewLifecycleOwner(), locations -> {
            tvStatLocations.setText(String.valueOf(locations != null ? locations.size() : 0));
        });
    }

    private void setupMenuActions() {
        btnEditProfile.setOnClickListener(v -> showEditNameDialog());

        btnLanguage.setOnClickListener(v -> showLanguageDialog());

        btnPrivacy.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), PrivacyPolicyActivity.class);
            intent.putExtra("lang", viewModel.getAppLanguage().getValue());
            startActivity(intent);
        });

        btnChangePassword.setOnClickListener(v -> {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null) {
                FirebaseAuth.getInstance().sendPasswordResetEmail(user.getEmail())
                    .addOnSuccessListener(aVoid -> Toast.makeText(getContext(), "Reset email sent!", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            navigateToMain();
        });

        btnDeleteAccount.setOnClickListener(v -> {
            final Activity activity = getActivity();
            if (activity == null) return;

            String lang = viewModel.getAppLanguage().getValue();
            boolean isRu = "Russian".equals(lang);

            new AlertDialog.Builder(activity)
                .setTitle(isRu ? "Удаление аккаунта" : "Remove account")
                .setMessage(isRu ? "Вы уверены? Это действие безвозвратно удалит ваш аккаунт и все данные. Потребуется повторный вход для подтверждения." 
                                 : "Are you sure? This will permanently delete your account and all data. For security, you will need to re-login to confirm.")
                .setPositiveButton(isRu ? "Удалить" : "Delete", (dialog, which) -> {
                    deleteUserAccount();
                })
                .setNegativeButton(isRu ? "Отмена" : "Cancel", null)
                .show();
        });

        viewModel.getAppLanguage().observe(getViewLifecycleOwner(), this::updateUITexts);
    }

    private void deleteUserAccount() {
        final Activity activity = getActivity();
        if (activity == null) return;

        final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            navigateToMain();
            return;
        }

        final String lang = viewModel.getAppLanguage().getValue();
        final boolean isRu = "Russian".equals(lang);

        Toast.makeText(activity, isRu ? "Удаление..." : "Deleting...", Toast.LENGTH_SHORT).show();

        user.delete().addOnCompleteListener(task -> {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            
            if (task.isSuccessful()) {
                Log.d("ProfileFragment", "User deleted successfully");
                if (activity != null) {
                    Toast.makeText(activity.getApplicationContext(), 
                        isRu ? "Аккаунт успешно удален" : "Account successfully deleted", Toast.LENGTH_SHORT).show();
                }
            } else {
                Log.e("ProfileFragment", "Delete failed", task.getException());
                if (activity != null) {
                    Toast.makeText(activity.getApplicationContext(), 
                        isRu ? "Ошибка безопасности: Пожалуйста, войдите снова, чтобы удалить аккаунт." 
                             : "Security: Please re-login first to confirm account deletion.", Toast.LENGTH_LONG).show();
                }
            }

            auth.signOut();
            navigateToMain();
        });
    }

    private void showEditNameDialog() {
        android.widget.EditText et = new android.widget.EditText(getContext());
        et.setText(tvProfileName.getText().toString().equals("No Name Set") ? "" : tvProfileName.getText());
        et.setHint("Enter your name");
        
        new AlertDialog.Builder(getContext())
                .setTitle("Edit Name")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = et.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        viewModel.setUserName(newName);
                        Toast.makeText(getContext(), "Name updated!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showLanguageDialog() {
        String[] langs = {"English", "Russian"};
        new AlertDialog.Builder(getContext())
                .setTitle("Select Language")
                .setItems(langs, (dialog, which) -> {
                    viewModel.setAppLanguage(langs[which]);
                })
                .show();
    }

    private void updateUITexts(String lang) {
        boolean isRu = "Russian".equals(lang);
        
        tvProfileTitle.setText(isRu ? "Профиль" : "Profile");
        
        tvLabelPlants.setText(isRu ? "Растения" : "Plants");
        tvLabelLocations.setText(isRu ? "Локации" : "Locations");

        btnEditProfile.setText(isRu ? "Редактировать профиль" : "Edit profile");
        btnLanguage.setText(isRu ? "Язык" : "Language");
        btnPrivacy.setText(isRu ? "Политика конфиденциальности" : "Privacy Policy");
        btnChangePassword.setText(isRu ? "Сменить пароль" : "Change Password");
        btnLogout.setText(isRu ? "Выйти" : "Log Out");
        btnDeleteAccount.setText(isRu ? "Удалить аккаунт" : "Remove account");
    }

    private void setupDarkMode() {
        viewModel.getDarkMode().observe(getViewLifecycleOwner(), isDark -> {
            if (isDark != null && swDarkMode.isChecked() != isDark) {
                swDarkMode.setChecked(isDark);
            }
            if (isDark != null) {
                AppCompatDelegate.setDefaultNightMode(isDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
            }
        });

        swDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (viewModel.getDarkMode().getValue() == null || isChecked != viewModel.getDarkMode().getValue()) {
                viewModel.setDarkMode(isChecked);
            }
        });
    }

    private void navigateToMain() {
        Activity activity = getActivity();
        if (activity == null) return;
        
        Intent intent = new Intent(activity, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}

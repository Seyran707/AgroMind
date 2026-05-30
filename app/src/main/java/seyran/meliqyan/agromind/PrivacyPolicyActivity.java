package seyran.meliqyan.agromind;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

public class PrivacyPolicyActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy_policy);

        Toolbar toolbar = findViewById(R.id.toolbarPrivacy);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        TextView tvPrivacyPolicy = findViewById(R.id.tvPrivacyPolicy);
        
        String lang = getIntent().getStringExtra("lang");
        if (lang == null) lang = "English";

        setPolicyText(tvPrivacyPolicy, lang);
    }

    private void setPolicyText(TextView textView, String lang) {
        if ("Russian".equals(lang)) {
            setTitle("Политика конфиденциальности");
            textView.setText("Политика конфиденциальности – AgroMind\n\n" +
                    "Последнее обновление: 25 мая 2026 г.\n\n" +
                    "Добро пожаловать в AgroMind. Мы уделяем большое внимание безопасности и конфиденциальности ваших личных данных. Настоящая Политика конфиденциальности описывает, как приложение AgroMind собирает, использует и защищает информацию пользователей.\n\n" +
                    "1. Собираемые данные\n\n" +
                    "1.1 Личные данные\n" +
                    "Адрес электронной почты, данные профиля и информация для аутентификации (Firebase Authentication).\n\n" +
                    "1.2 Камера и изображения\n" +
                    "Приложение использует камеру устройства для захвата и анализа изображений растений. Фотографии могут временно или постоянно сохраняться в Firebase Storage для обеспечения функциональности сервиса.\n\n" +
                    "1.3 Данные о местоположении\n" +
                    "AgroMind может запрашивать доступ к местоположению для работы с картами, включая отметку расположения полей или растений и визуализацию данных на карте.\n\n" +
                    "1.4 Данные чата\n" +
                    "Сообщения, отправляемые через внутренний чат приложения, сохраняются для обеспечения непрерывности диалога и улучшения качества поддержки.\n\n" +
                    "1.5 Уведомления\n" +
                    "Мы используем Firebase Cloud Messaging для отправки важных уведомлений о состоянии ваших растений, напоминаний или обновлений приложения.\n\n" +
                    "2. Использование данных\n" +
                    "Собранная информация используется для:\n" +
                    "- Обеспечения корректной работы всех функций приложения;\n" +
                    "- Проведения точного анализа состояния растений;\n" +
                    "- Управления аккаунтами пользователей и их персонализации;\n" +
                    "- Сохранения истории анализов и логов;\n" +
                    "- Предоставления сервисов на базе карт и геолокации;\n" +
                    "- Эффективной коммуникации с пользователями;\n" +
                    "- Постоянного улучшения качества предоставляемых услуг.\n\n" +
                    "3. Хранение и безопасность\n" +
                    "AgroMind использует инфраструктуру Google Firebase для надежного хранения и защиты данных. Мы применяем современные технические и организационные меры для защиты вашей информации от несанкционированного доступа, изменения или раскрытия.\n\n" +
                    "4. Сторонние сервисы\n" +
                    "Приложение интегрирует следующие сервисы сторонних разработчиков:\n" +
                    "- Google Firebase (Auth, Firestore, Storage, Messaging)\n" +
                    "- Google Maps API\n" +
                    "- OSMDroid\n" +
                    "- Glide (для обработки изображений)\n\n" +
                    "Эти сервисы обрабатывают данные в соответствии со своими политиками конфиденциальности.\n\n" +
                    "5. Права пользователя\n" +
                    "Вы имеете право:\n" +
                    "- Обновлять или изменять данные своего профиля;\n" +
                    "- Запросить полное удаление своего аккаунта и связанных с ним данных;\n" +
                    "- Управлять разрешениями на отправку уведомлений через настройки телефона.\n\n" +
                    "6. Защита данных детей\n" +
                    "Приложение AgroMind не предназначено для лиц младше 13 лет. Мы намеренно не собираем информацию о детях.\n\n" +
                    "7. Изменения в политике\n" +
                    "Мы оставляем за собой право вносить изменения в данную Политику. Актуальная версия всегда доступна в приложении с указанием даты последнего обновления.\n\n" +
                    "8. Обратная связь\n" +
                    "Если у вас возникли вопросы, пожалуйста, свяжитесь с нами: agromind2026@gmail.com");
        } else {
            setTitle("Privacy Policy");
            textView.setText("Privacy Policy – AgroMind\n\n" +
                    "Last updated: May 25, 2026\n\n" +
                    "Welcome to AgroMind. We value the security and privacy of your personal data. This Privacy Policy describes how the AgroMind app collects, uses, and protects user information.\n\n" +
                    "1. Data Collection\n\n" +
                    "1.1 Personal Data\n" +
                    "Email address, profile details, and authentication information (Firebase Authentication).\n\n" +
                    "1.2 Camera and Images\n" +
                    "The app uses the device's camera to capture and analyze plant images. Photos may be stored in Firebase Storage to ensure service functionality.\n\n" +
                    "1.3 Location Data\n" +
                    "AgroMind may request access to your location for mapping features, including marking field or plant locations and data visualization.\n\n" +
                    "1.4 Chat Data\n" +
                    "Messages sent through the app's internal chat are stored to maintain conversation history and improve support quality.\n\n" +
                    "1.5 Notifications\n" +
                    "We use Firebase Cloud Messaging to send important notifications regarding your plants, reminders, or app updates.\n\n" +
                    "2. How We Use Data\n" +
                    "We use the collected information to:\n" +
                    "- Provide and maintain all app features;\n" +
                    "- Perform accurate plant analysis;\n" +
                    "- Manage and personalize user accounts;\n" +
                    "- Save analysis history and logs;\n" +
                    "- Provide map and location-based services;\n" +
                    "- Communicate with users effectively;\n" +
                    "- Continuously improve our services.\n\n" +
                    "3. Data Storage and Security\n" +
                    "AgroMind uses Google Firebase infrastructure for secure data storage and protection. We implement modern technical and organizational measures to safeguard your information from unauthorized access, alteration, or disclosure.\n\n" +
                    "4. Third-Party Services\n" +
                    "The app integrates the following third-party services:\n" +
                    "- Google Firebase (Auth, Firestore, Storage, Messaging)\n" +
                    "- Google Maps API\n" +
                    "- OSMDroid\n" +
                    "- Glide\n\n" +
                    "5. User Rights\n" +
                    "You have the right to:\n" +
                    "- Update or change your profile information;\n" +
                    "- Request complete deletion of your account and associated data;\n" +
                    "- Manage notification permissions through your device settings.\n\n" +
                    "6. Children's Privacy\n" +
                    "The AgroMind app is not intended for individuals under 13. We do not knowingly collect information from children.\n\n" +
                    "7. Policy Changes\n" +
                    "We reserve the right to update this Policy. The current version will always be available in the app with the latest update date.\n\n" +
                    "8. Contact Us\n" +
                    "If you have any questions, please contact us at: agromind2026@gmail.com");
        }
    }
}

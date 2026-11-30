package com.wangzhenhua.pbvault;

import android.content.Context;
import android.content.SharedPreferences;

/** 界面多语言。文案集中在这里，加语言只需要加一列。 */
public final class Lang {

    public static final String[] CODES  = {"zh", "en", "ja", "ko", "es", "fr", "de", "ru"};
    public static final String[] NAMES  = {"简体中文", "English", "日本語", "한국어", "Español", "Français", "Deutsch", "Русский"};

    private static final String[] KEYS = {
        "author", "sec_file", "pick_file", "no_file", "hint_choose",
        "sec_password", "pw_hint", "gen_strong", "pw_generated",
        "sec_ops", "btn_encrypt", "btn_decrypt",
        "sec_progress", "done_open", "open_file",
        "str_very_strong", "str_strong", "str_medium", "str_weak",
        "ready", "selected", "size_unknown",
        "start_encrypt", "start_decrypt",
        "err_io", "err_crypto", "err_auth", "err_empty", "err_unknown",
        "done_time", "done", "failed",
        "choose_app", "no_app", "lang_title", "progress_fmt"
    };

    // 每行一条文案，列顺序与 CODES 一致：zh, en, ja, ko, es, fr, de, ru
    private static final String[][] T = {
        // author
        {"作者 王振华", "by Zhenhua Wang", "作者 王振華", "제작자 왕전화", "por Zhenhua Wang", "par Zhenhua Wang", "von Zhenhua Wang", "автор: Чжэньхуа Ван"},
        // sec_file
        {"文件", "File", "ファイル", "파일", "Archivo", "Fichier", "Datei", "Файл"},
        // pick_file
        {"选择文件", "Select file", "ファイルを選択", "파일 선택", "Elegir archivo", "Choisir un fichier", "Datei wählen", "Выбрать файл"},
        // no_file
        {"还没有选择文件", "No file selected", "ファイル未選択", "파일 없음", "Sin archivo", "Aucun fichier", "Keine Datei", "Файл не выбран"},
        // hint_choose
        {"选好文件后，下面才会亮起来", "Buttons unlock once a file is chosen", "ファイルを選ぶと下が有効になります", "파일을 고르면 아래가 활성화됩니다", "Los botones se activan al elegir un archivo", "Les boutons s'activent après le choix", "Schaltflächen werden danach aktiv", "Кнопки станут активны после выбора"},
        // sec_password
        {"密码", "Password", "パスワード", "비밀번호", "Contraseña", "Mot de passe", "Passwort", "Пароль"},
        // pw_hint
        {"输入密码（≥8 位）", "Password (8+ characters)", "パスワード（8 文字以上）", "비밀번호 (8자 이상)", "Contraseña (8+ caracteres)", "Mot de passe (8+ caractères)", "Passwort (8+ Zeichen)", "Пароль (от 8 символов)"},
        // gen_strong
        {"生成强密码", "Generate strong password", "強力なパスワードを生成", "강력한 비밀번호 생성", "Generar contraseña fuerte", "Générer un mot de passe fort", "Starkes Passwort erzeugen", "Сгенерировать пароль"},
        // pw_generated
        {"已生成 20 位随机密码", "Generated a 20-character password", "20 文字のランダムパスワードを生成しました", "20자리 비밀번호를 생성했습니다", "Contraseña de 20 caracteres generada", "Mot de passe de 20 caractères généré", "20-stelliges Passwort erzeugt", "Создан пароль из 20 символов"},
        // sec_ops
        {"操作", "Actions", "操作", "작업", "Acciones", "Actions", "Aktionen", "Действия"},
        // btn_encrypt
        {"开始加密", "Encrypt", "暗号化", "암호화", "Cifrar", "Chiffrer", "Verschlüsseln", "Зашифровать"},
        // btn_decrypt
        {"开始解密", "Decrypt", "復号", "복호화", "Descifrar", "Déchiffrer", "Entschlüsseln", "Расшифровать"},
        // sec_progress
        {"进度", "Progress", "進捗", "진행률", "Progreso", "Progression", "Fortschritt", "Прогресс"},
        // done_open
        {"完成，可以打开它", "Done — you can open it", "完了。開けます", "완료되었습니다. 열 수 있습니다", "Listo, puedes abrirlo", "Terminé, vous pouvez l'ouvrir", "Fertig, kann geöffnet werden", "Готово, можно открыть"},
        // open_file
        {"打开文件", "Open file", "ファイルを開く", "파일 열기", "Abrir archivo", "Ouvrir le fichier", "Datei öffnen", "Открыть файл"},
        // str_very_strong
        {"极强", "Very strong", "非常に強い", "매우 강함", "Muy fuerte", "Très fort", "Sehr stark", "Очень надёжный"},
        // str_strong
        {"强", "Strong", "強い", "강함", "Fuerte", "Fort", "Stark", "Надёжный"},
        // str_medium
        {"中等", "Medium", "普通", "보통", "Media", "Moyen", "Mittel", "Средний"},
        // str_weak
        {"弱", "Weak", "弱い", "약함", "Débil", "Faible", "Schwach", "Слабый"},
        // ready
        {"已就绪，选择加密或解密", "Ready — choose encrypt or decrypt", "準備完了。暗号化か復号を選んでください", "준비 완료. 암호화 또는 복호화를 선택하세요", "Listo: elige cifrar o descifrar", "Prêt : chiffrer ou déchiffrer", "Bereit – verschlüsseln oder entschlüsseln", "Готово: выберите действие"},
        // selected
        {"已选择：", "Selected: ", "選択中：", "선택됨: ", "Seleccionado: ", "Sélection : ", "Ausgewählt: ", "Выбрано: "},
        // size_unknown
        {"大小未知", "size unknown", "サイズ不明", "크기 알 수 없음", "tamaño desconocido", "taille inconnue", "Größe unbekannt", "размер неизвестен"},
        // start_encrypt
        {"开始加密…", "Encrypting…", "暗号化中…", "암호화 중…", "Cifrando…", "Chiffrement…", "Verschlüsseln…", "Шифрование…"},
        // start_decrypt
        {"开始解密…", "Decrypting…", "復号中…", "복호화 중…", "Descifrando…", "Déchiffrement…", "Entschlüsseln…", "Расшифровка…"},
        // err_io
        {"文件读写失败", "File read/write failed", "ファイルの読み書きに失敗", "파일 읽기/쓰기 실패", "Error de lectura/escritura", "Échec de lecture/écriture", "Datei-Lese-/Schreibfehler", "Ошибка чтения/записи"},
        // err_crypto
        {"加密运算失败", "Crypto operation failed", "暗号処理に失敗", "암호 연산 실패", "Falló la operación criptográfica", "Échec de l'opération cryptographique", "Krypto-Operation fehlgeschlagen", "Сбой криптооперации"},
        // err_auth
        {"密码错误或文件已损坏", "Wrong password or corrupted file", "パスワードが違うかファイルが壊れています", "비밀번호가 틀렸거나 파일이 손상되었습니다", "Contraseña incorrecta o archivo dañado", "Mot de passe erroné ou fichier corrompu", "Falsches Passwort oder beschädigte Datei", "Неверный пароль или файл повреждён"},
        // err_empty
        {"输出为空", "Output is empty", "出力が空です", "출력이 비어 있습니다", "La salida está vacía", "La sortie est vide", "Ausgabe ist leer", "Пустой результат"},
        // err_unknown
        {"未知错误", "Unknown error", "不明なエラー", "알 수 없는 오류", "Error desconocido", "Erreur inconnue", "Unbekannter Fehler", "Неизвестная ошибка"},
        // done_time
        {"完成，用时 %.2f 秒", "Done in %.2f s", "完了（%.2f 秒）", "완료 (%.2f초)", "Listo en %.2f s", "Terminé en %.2f s", "Fertig in %.2f s", "Готово за %.2f с"},
        // done
        {"完成", "Done", "完了", "완료", "Listo", "Terminé", "Fertig", "Готово"},
        // failed
        {"失败：", "Failed: ", "失敗：", "실패: ", "Error: ", "Échec : ", "Fehlgeschlagen: ", "Ошибка: "},
        // choose_app
        {"选择打开方式", "Open with", "開くアプリを選択", "앱 선택", "Abrir con", "Ouvrir avec", "Öffnen mit", "Открыть с помощью"},
        // no_app
        {"没有可用的打开方式", "No app can open this", "開けるアプリがありません", "열 수 있는 앱이 없습니다", "Ninguna app puede abrirlo", "Aucune application compatible", "Keine passende App", "Нет подходящего приложения"},
        // lang_title
        {"语言", "Language", "言語", "언어", "Idioma", "Langue", "Sprache", "Язык"},
        // progress_fmt
        {"%.1f %%", "%.1f %%", "%.1f %%", "%.1f %%", "%.1f %%", "%.1f %%", "%.1f %%", "%.1f %%"},
    };

    private Lang() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("pbvault", Context.MODE_PRIVATE);
    }

    /** 当前语言代码；默认跟随系统，认不出就用英文。 */
    public static String current(Context c) {
        String saved = prefs(c).getString("lang", null);
        if (saved != null) return saved;
        String sys = java.util.Locale.getDefault().getLanguage();
        for (String code : CODES) if (code.equals(sys)) return code;
        return "en";
    }

    public static void set(Context c, String code) {
        prefs(c).edit().putString("lang", code).apply();
    }

    public static int index(Context c) {
        String cur = current(c);
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(cur)) return i;
        return 1;
    }

    public static String t(Context c, String key) {
        int col = index(c);
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(key)) return T[i][col];
        }
        return key;
    }

    public static String f(Context c, String key, Object... args) {
        return String.format(java.util.Locale.US, t(c, key), args);
    }

    /** 把 native 返回码翻译成本地化文案。 */
    public static String error(Context c, int rc) {
        switch (rc) {
            case -1: return t(c, "err_io");
            case -2: return t(c, "err_crypto");
            case -3: return t(c, "err_auth");
            case -10: return t(c, "err_empty");
            default: return t(c, "err_unknown");
        }
    }
}

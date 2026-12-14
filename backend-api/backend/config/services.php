<?php

return [

    /*
    |--------------------------------------------------------------------------
    | Third Party Services
    |--------------------------------------------------------------------------
    |
    | This file is for storing the credentials for third party services such
    | as Resend, Postmark, AWS, and more. This file provides the de facto
    | location for this type of information, allowing packages to have
    | a conventional file to locate the various service credentials.
    |
    */

    'postmark' => [
        'key' => env('POSTMARK_API_KEY'),
    ],

    'resend' => [
        'key' => env('RESEND_API_KEY'),
    ],

    'ses' => [
        'key' => env('AWS_ACCESS_KEY_ID'),
        'secret' => env('AWS_SECRET_ACCESS_KEY'),
        'region' => env('AWS_DEFAULT_REGION', 'us-east-1'),
    ],

    'slack' => [
        'notifications' => [
            'bot_user_oauth_token' => env('SLACK_BOT_USER_OAUTH_TOKEN'),
            'channel' => env('SLACK_BOT_USER_DEFAULT_CHANNEL'),
        ],
    ],

    'google' => [
        'client_id' => env('GOOGLE_CLIENT_ID'),
        'client_secret' => env('GOOGLE_CLIENT_SECRET'),
        'redirect' => env('GOOGLE_REDIRECT_URI'),
        'client_ids' => array_filter(explode(',', (string) env('GOOGLE_CLIENT_IDS', ''))),
    ],

    /*
     * Konfigurasi Voice Chat Ruang Privat (LiveKit WebRTC):
     * diisi lewat .env (LIVEKIT_URL, LIVEKIT_API_KEY, LIVEKIT_API_SECRET)
     * dan dipakai oleh LayananTokenVoice untuk menerbitkan token JWT peserta.
     */
    'livekit' => [
        'url' => env('LIVEKIT_URL'),
        'key' => env('LIVEKIT_API_KEY'),
        'secret' => env('LIVEKIT_API_SECRET'),
    ],

    /*
     * Konfigurasi Voice Chat Ruang Publik (Unity Vivox) jika diaktifkan di sisi server.
     */
    'vivox' => [
        'server' => env('VIVOX_SERVER'),
        'domain' => env('VIVOX_DOMAIN'),
        'issuer' => env('VIVOX_ISSUER'),
        'secret_key' => env('VIVOX_SECRET_KEY'),
    ],

    'edgegap' => [
        'url' => rtrim((string) env('EDGEGAP_API_URL', 'https://api.edgegap.com'), '/'),
        'token' => env('EDGEGAP_API_TOKEN'),
        'app_name' => env('EDGEGAP_APP_NAME'),
        'app_version' => env('EDGEGAP_APP_VERSION'),
    ],

    'ai' => [
        'key' => env('GEMINI_API_KEY', env('AI_KEY', env('AI_API_KEY'))),
        'url' => env('AI_URL'),
        'model' => env('AI_MODEL', 'gemini-1.5-flash'),
    ],

    'ven' => [
        'encryption_key' => env('VEN_CUSTOM_KEY'),
    ],

    'fcm' => [
        'project_id' => env('FCM_PROJECT_ID'),
        'credentials_json' => env('FCM_CREDENTIALS_JSON'),
        'access_token' => env('FCM_ACCESS_TOKEN'),
    ],

];

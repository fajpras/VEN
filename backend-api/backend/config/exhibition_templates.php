<?php

return [
    /*
    |--------------------------------------------------------------------------
    | Exhibition Templates Configuration
    |--------------------------------------------------------------------------
    |
    | Batas jumlah maksimal panel (wall) dan objek (floor) untuk setiap
    | template pameran virtual 3D VEN (Small, Medium, Big, Event).
    |
    */
    'templates' => [
        'template01' => [
            'name' => 'Small',
            'max_panels' => 9,
            'max_objects' => 9,
            'tipe' => 'kecil',
            'aliases' => ['tpl_small', 'small', 'template01', 'template011'],
        ],
        'template02' => [
            'name' => 'Medium',
            'max_panels' => 14,
            'max_objects' => 14,
            'tipe' => 'sedang',
            'aliases' => ['tpl_medium', 'medium', 'template02'],
        ],
        'template03' => [
            'name' => 'Big',
            'max_panels' => 21,
            'max_objects' => 21,
            'tipe' => 'besar',
            'aliases' => ['tpl_big', 'big', 'template03'],
        ],
        'template04' => [
            'name' => 'Event',
            'max_panels' => 60,
            'max_objects' => 60,
            'tipe' => 'acara',
            'aliases' => ['tpl_event', 'event', 'template04'],
        ],
    ],

    /*
    |--------------------------------------------------------------------------
    | Daftar Kata Kasar / Profanity
    |--------------------------------------------------------------------------
    |
    | Daftar kata terlarang untuk validasi pameran. Jika terdeteksi,
    | server akan mengembalikan HTTP 422 dengan pesan "mengandung kata kasar".
    |
    */
    'banned_words' => [
        // Kata kasar / umpatan Indonesia & Inggris
        'anjing', 'anjir', 'anjay', 'babi', 'bangsat', 'bajingan', 'kampret',
        'keparat', 'brengsek', 'bedebah', 'sialan', 'laknat', 'setan', 'iblis',
        'tai', 'tahi', 'tokai', 'berak', 'tolol', 'goblok', 'goblog', 'bego',
        'begok', 'idiot', 'dungu', 'oon', 'geblek', 'pecundang', 'pecun',
        // Kata jorok / vulgar / pornografi
        'kontol', 'memek', 'jembut', 'pantek', 'puki', 'pukimak', 'ngentot',
        'entot', 'ngewe', 'ewe', 'perek', 'lonte', 'pelacur', 'sundal',
        'jablay', 'itil', 'tetek', 'toket', 'coli', 'colmek', 'bokep',
        'porno', 'porn', 'mesum', 'cabul', 'seks', 'sex', 'masturbasi',
        'penis', 'vagina', 'bugil', 'telanjang',
        // Bahasa Inggris
        'fuck', 'fucker', 'fucking', 'shit', 'bullshit', 'asshole', 'bitch',
        'bastard', 'dick', 'cock', 'pussy', 'cunt', 'whore', 'slut', 'nigger',
        'nigga', 'faggot', 'retard',
    ],
];

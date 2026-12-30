<?php

namespace Tests\Unit;

use App\Services\ProfanityFilter;
use Illuminate\Validation\ValidationException;
use Tests\TestCase;

class ProfanityFilterUnitTest extends TestCase
{
    public function test_teks_bersih_mengembalikan_false(): void
    {
        config()->set('exhibition_templates.banned_words', ['kasar', 'kotor']);

        $this->assertFalse(ProfanityFilter::containsProfanity('Pameran Seni Digital 3D'));
        $this->assertFalse(ProfanityFilter::containsProfanity(null, '   '));
    }

    public function test_teks_mengandung_kata_kasar_atau_leetspeak_mengembalikan_true(): void
    {
        config()->set('exhibition_templates.banned_words', ['kasar', 'bodoh']);

        $this->assertTrue(ProfanityFilter::containsProfanity('Judul ini sangat kasar'));
        $this->assertTrue(ProfanityFilter::containsProfanity('Komentar b0d0h dengan angka'));
        $this->assertTrue(ProfanityFilter::containsProfanity('Teks bersih', 'Ada kata k454r di sini'));
    }

    public function test_ensure_clean_melempar_validation_exception_untuk_field_bermasalah(): void
    {
        config()->set('exhibition_templates.banned_words', ['kasar']);

        $caught = null;
        try {
            ProfanityFilter::ensureClean([
                'judul' => 'Karya bersih',
                'deskripsi' => 'Isi deskripsi kasar',
            ], 'Konten mengandung kata kasar');
        } catch (ValidationException $e) {
            $caught = $e;
        }

        $this->assertNotNull($caught);
        $this->assertCount(1, $caught->errors());
        $this->assertEquals(['Konten mengandung kata kasar'], $caught->errors()['deskripsi']);
    }

    public function test_daftar_kata_terlarang_kosong_mengembalikan_false(): void
    {
        config()->set('exhibition_templates.banned_words', []);

        $this->assertFalse(ProfanityFilter::containsProfanity('Teks apa pun'));
    }
}

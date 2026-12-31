<?php

namespace Tests\Unit;

use App\Services\Diskusi\JendelaSesi;
use Illuminate\Support\Carbon;
use Tests\TestCase;

class JendelaSesiUnitTest extends TestCase
{
    protected function tearDown(): void
    {
        Carbon::setTestNow();
        parent::tearDown();
    }

    public function test_berlaku_di_dalam_dan_di_luar_jendela_waktu(): void
    {
        $jadwal = Carbon::parse('2026-12-28 10:00:00', 'UTC');

        // 10 menit sebelum jadwal (masih dalam batas MENIT_SEBELUM = 15) -> berlaku
        Carbon::setTestNow($jadwal->copy()->subMinutes(10));
        $this->assertTrue(JendelaSesi::berlaku($jadwal, 30));

        // 20 menit sebelum jadwal -> belum berlaku
        Carbon::setTestNow($jadwal->copy()->subMinutes(20));
        $this->assertFalse(JendelaSesi::berlaku($jadwal, 30));

        // 25 menit setelah jadwal dengan durasi 30 menit -> masih berlaku
        Carbon::setTestNow($jadwal->copy()->addMinutes(25));
        $this->assertTrue(JendelaSesi::berlaku($jadwal, 30));

        // 40 menit setelah jadwal dengan durasi 30 menit -> sudah berakhir
        Carbon::setTestNow($jadwal->copy()->addMinutes(40));
        $this->assertFalse(JendelaSesi::berlaku($jadwal, 30));
    }

    public function test_bentrok_jadwal_sesi_diskusi(): void
    {
        $mulaiA = Carbon::parse('2026-12-28 10:00:00', 'UTC');
        $mulaiBTumpangTindih = Carbon::parse('2026-12-28 10:30:00', 'UTC');
        $mulaiBAman = Carbon::parse('2026-12-28 11:00:00', 'UTC');

        $this->assertTrue(JendelaSesi::bentrok($mulaiA, $mulaiBTumpangTindih, 60, 60));
        $this->assertFalse(JendelaSesi::bentrok($mulaiA, $mulaiBAman, 60, 60));
    }

    public function test_batas_mulai_dan_selesai_sesuai_konstanta(): void
    {
        $sekarang = Carbon::parse('2026-12-28 12:00:00', 'UTC');
        Carbon::setTestNow($sekarang);

        $this->assertNotNull(JendelaSesi::mulai());
        $this->assertEquals(15, JendelaSesi::mulai()->diffInMinutes($sekarang));
        $this->assertEquals(15, $sekarang->diffInMinutes(JendelaSesi::selesai()));
    }
}

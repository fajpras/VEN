<?php

namespace App\Notifications;

use App\Models\Pengguna;
use App\Models\Undangan;
use App\Notifications\Channels\FcmChannel;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Notifications\Notification;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

/**
 * Notifikasi terpadu untuk seluruh siklus pengajuan & sesi Ruang Privat:
 * - pengajuan_dibuat
 * - pengajuan_disetujui
 * - pengajuan_ditolak
 * - pengajuan_dibatalkan
 * - pengingat_sesi
 * - undangan_diterima
 */
class NotifikasiUndanganPrivat extends Notification implements ShouldQueue
{
    use Queueable;

    public const EVENT_PENGAJUAN_DIBUAT = 'pengajuan_dibuat';
    public const EVENT_PENGAJUAN_DISETUJUI = 'pengajuan_disetujui';
    public const EVENT_PENGAJUAN_DITOLAK = 'pengajuan_ditolak';
    public const EVENT_PENGAJUAN_DIBATALKAN = 'pengajuan_dibatalkan';
    public const EVENT_PENGINGAT_SESI = 'pengingat_sesi';
    public const EVENT_UNDANGAN_DITERIMA = 'undangan_diterima';

    public function __construct(
        public readonly string $event,
        public readonly int $idUndangan,
        public readonly string $judulPameran,
        public readonly string $waktuWib,
        public readonly string $judul,
        public readonly string $pesan,
        public readonly string $idempotencyKey,
        public readonly ?string $alasan = null,
    ) {}

    /**
     * Kirim notifikasi secara idempoten (cegah notifikasi ganda untuk peristiwa & penerima yang sama).
     */
    public static function kirimSekali(
        Pengguna $penerima,
        string $event,
        Undangan $undangan,
        ?string $alasan = null,
    ): bool {
        $undangan->loadMissing('ruangan.pameran', 'pengguna');
        $judulPameran = $undangan->ruangan?->pameran?->judul ?? 'Pameran VEN';
        $waktuWib = $undangan->waktu
            ? Carbon::parse($undangan->waktu)->setTimezone('Asia/Jakarta')->format('d M Y, H:i') . ' WIB'
            : '-';

        $idempotencyKey = sprintf('%s:%d:%s', $event, $undangan->id_undangan, $penerima->id_pengguna);

        // Cek idempotency pada tabel notifications milik penerima
        $sudahAda = DB::table('notifications')
            ->where('notifiable_id', $penerima->id_pengguna)
            ->where('type', self::class)
            ->where('data', 'like', '%"idempotency_key":"'.$idempotencyKey.'"%')
            ->exists();

        if ($sudahAda) {
            return false;
        }

        [$judul, $pesan] = self::susunTeks($event, $judulPameran, $waktuWib, $undangan, $alasan);

        $penerima->notify(new self(
            event: $event,
            idUndangan: (int) $undangan->id_undangan,
            judulPameran: $judulPameran,
            waktuWib: $waktuWib,
            judul: $judul,
            pesan: $pesan,
            idempotencyKey: $idempotencyKey,
            alasan: $alasan,
        ));

        return true;
    }

    /**
     * @return array{0: string, 1: string}
     */
    private static function susunTeks(
        string $event,
        string $judulPameran,
        string $waktuWib,
        Undangan $undangan,
        ?string $alasan,
    ): array {
        $namaPengaju = $undangan->pengguna?->nama_panggilan ?: ($undangan->pengguna?->nama ?? 'Pengguna');

        return match ($event) {
            self::EVENT_PENGAJUAN_DIBUAT => [
                'Pengajuan Ruang Privat Baru',
                "{$namaPengaju} mengajukan sesi ruang privat pada pameran \"{$judulPameran}\" ({$waktuWib}).",
            ],
            self::EVENT_PENGAJUAN_DISETUJUI => [
                'Pengajuan Ruang Privat Disetujui',
                "Sesi ruang privat Anda untuk \"{$judulPameran}\" pada {$waktuWib} telah disetujui.",
            ],
            self::EVENT_PENGAJUAN_DITOLAK => [
                'Pengajuan Ruang Privat Ditolak',
                "Pengajuan ruang privat Anda untuk \"{$judulPameran}\" ditolak." . ($alasan ? " Alasan: {$alasan}" : ''),
            ],
            self::EVENT_PENGAJUAN_DIBATALKAN => [
                'Sesi Ruang Privat Dibatalkan',
                "Sesi ruang privat pada \"{$judulPameran}\" ({$waktuWib}) telah dibatalkan." . ($alasan ? " Alasan: {$alasan}" : ''),
            ],
            self::EVENT_PENGINGAT_SESI => [
                'Sesi Ruang Privat Segera Dimulai',
                "Sesi ruang privat \"{$judulPameran}\" akan dimulai pada {$waktuWib}. Anda sudah bisa bersiap masuk.",
            ],
            self::EVENT_UNDANGAN_DITERIMA => [
                'Undangan Ruang Privat Diterima',
                "Anda terdaftar pada sesi ruang privat \"{$judulPameran}\" ({$waktuWib}).",
            ],
            default => [
                'Pembaruan Ruang Privat',
                "Ada pembaruan untuk sesi ruang privat pada \"{$judulPameran}\".",
            ],
        };
    }

    /**
     * @return array<int, string>
     */
    public function via(object $notifiable): array
    {
        return ['database', FcmChannel::class];
    }

    /**
     * @return array<string, mixed>
     */
    public function toArray(object $notifiable): array
    {
        return [
            'event' => $this->event,
            'id_undangan' => $this->idUndangan,
            'judul_pameran' => $this->judulPameran,
            'waktu_wib' => $this->waktuWib,
            'judul' => $this->judul,
            'pesan' => $this->pesan,
            'alasan' => $this->alasan,
            'deep_link' => "ven://jadwal/undangan/{$this->idUndangan}",
            'idempotency_key' => $this->idempotencyKey,
        ];
    }

    /**
     * @return array<string, mixed>
     */
    public function toFcm(object $notifiable): array
    {
        return [
            'title' => $this->judul,
            'body' => $this->pesan,
            'data' => [
                'event' => $this->event,
                'id_undangan' => (string) $this->idUndangan,
                'deep_link' => "ven://jadwal/undangan/{$this->idUndangan}",
            ],
        ];
    }
}

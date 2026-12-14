<?php

namespace App\Services\Diskusi;

use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;

final class PenjagaAksesRuangan
{
    /**
     * Memastikan pengguna berhak mengakses ruangan diskusi: pameran dan pemilik harus aktif (404 jika tidak),
     * serta memiliki undangan berstatus disetujui yang sedang berada dalam jendela masuk sesi (403 jika ditolak).
     */
    public function pastikan(Ruangan $ruangan, Pengguna $pengguna): void
    {
        $ruangan->loadMissing('pameran.pengguna');

        if (! $ruangan->pameran || $ruangan->pameran->pengguna?->status !== 'aktif') {
            abort(404, 'Ruangan tidak ditemukan.');
        }

        $pemilik = $ruangan->pameran->id_pengguna;
        $adalahPemilik = $pemilik && hash_equals((string) $pemilik, (string) $pengguna->id_pengguna);

        $kueri = Undangan::query()
            ->where('id_ruangan', $ruangan->id_ruangan)
            ->where('status', 'disetujui');

        if (! $adalahPemilik) {
            $kueri->where('id_pengguna', $pengguna->id_pengguna);
        }

        $aktif = $kueri->get()->contains(fn (Undangan $u): bool => $u->bisaDimasukiSekarang());

        abort_unless($aktif, 403, 'Anda tidak berhak mengakses ruangan ini.');
    }
}

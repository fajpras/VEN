<?php

namespace App\Http\Controllers\Admin;

use App\Http\Controllers\Controller;
use App\Models\LogAktivitas;
use App\Models\LogKeamanan;
use Illuminate\Http\Request;
use Spatie\QueryBuilder\AllowedFilter;
use Spatie\QueryBuilder\QueryBuilder;

class LogController extends Controller
{
    /**
     * Menampilkan daftar log aktivitas terpaginasi (50 per halaman) dengan filter Spatie QueryBuilder dan sort default -id_log.
     */
    public function aktivitasIndex(Request $request)
    {
        $request->validate(['filter.id_pengguna' => ['nullable', 'uuid']]);

        $log = QueryBuilder::for(LogAktivitas::class)
            ->allowedFilters(...['id_request', 'entitas', 'endpoint', 'status', 'jenis', 'aksi', 'pesan', ...$this->filterUmum()])
            ->allowedSorts(...['waktu', 'id_log'])
            ->defaultSort('-id_log')
            ->paginate(50);

        return $this->ok($log);
    }

    public function aktivitasShow(LogAktivitas $log)
    {
        return $this->ok($log->load('pengguna'));
    }

    /**
     * Menampilkan daftar log keamanan terpaginasi (50 per halaman) dengan filter event, status_kode, rentang waktu, dan id_pengguna.
     */
    public function keamananIndex(Request $request)
    {
        $request->validate(['filter.id_pengguna' => ['nullable', 'uuid']]);

        $log = QueryBuilder::for(LogKeamanan::class)
            ->allowedFilters(...[
                'id_request', 'event', 'endpoint', 'method', 'ip_address', 'pesan',
                AllowedFilter::exact('status_kode'),
                AllowedFilter::callback('status', fn ($q, $v) => $q->where('status_kode', (int) $v)),
                ...$this->filterUmum(),
            ])
            ->allowedSorts(...['waktu', 'id_log', 'status_kode'])
            ->defaultSort('-id_log')
            ->paginate(50);

        return $this->ok($log);
    }

    public function keamananShow(LogKeamanan $log)
    {
        return $this->ok($log->load('pengguna'));
    }

    /**
     * Mengembalikan filter QueryBuilder umum untuk id_pengguna dan rentang kolom waktu (from/to).
     */
    private function filterUmum(): array
    {
        return [
            AllowedFilter::callback('id_pengguna', fn ($q, $v) => $q->where('id_pengguna', (string) $v)),
            AllowedFilter::callback('from', fn ($q, $v) => $q->where('waktu', '>=', $v)),
            AllowedFilter::callback('to', fn ($q, $v) => $q->where('waktu', '<=', $v)),
        ];
    }
}

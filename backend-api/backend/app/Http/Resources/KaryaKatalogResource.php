<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class KaryaKatalogResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id_karya'   => (string) $this->id_karya,
            'id_pameran' => (string) $this->id_pameran,
            'judul'      => (string) $this->judul,
            'jenis'      => (string) $this->jenis,
            'deskripsi'  => (string) ($this->deskripsi ?? ''),
            'file_url'   => $this->file_url,
            'kategori'   => $this->whenLoaded('kategori', fn () => [
                'id_kategori' => $this->kategori?->id_kategori,
                'nama'        => $this->kategori?->kategori,
            ]),
            'kreator'    => $this->whenLoaded('pengguna', fn () => [
                'id_pengguna'    => $this->pengguna?->id_pengguna,
                'nama'           => $this->pengguna?->nama,
                'nama_panggilan' => $this->pengguna?->nama_panggilan,
            ]),
            'posisi'     => $this->whenLoaded('objek', function () {
                $p = $this->objek?->posisi;

                return $p ? [
                    'x' => (float) $p->x,
                    'y' => (float) $p->y,
                    'z' => (float) $p->z,
                ] : null;
            }),
        ];
    }
}

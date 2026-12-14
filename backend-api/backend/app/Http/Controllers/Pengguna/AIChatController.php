<?php

namespace App\Http\Controllers\Pengguna;

use App\Http\Controllers\Controller;
use App\Http\Requests\TanyaAiRequest;
use App\Services\Ai\LayananAsistenVen;
use Illuminate\Http\JsonResponse;

class AIChatController extends Controller
{
    public function __construct(
        private readonly LayananAsistenVen $asisten,
    ) {}

    /**
     * Meneruskan pertanyaan pengguna, riwayat percakapan, dan preferensi bahasa (default 'id')
     * ke layanan asisten AI VEN beserta rekomendasi karya/pameran.
     */
    public function ask(TanyaAiRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $bahasa = $validated['bahasa'] ?? 'id';

        $hasil = $this->asisten->jawabDenganRekomendasi(
            pertanyaan: $validated['pertanyaan'],
            riwayat: $validated['riwayat'] ?? [],
            bahasa: $bahasa,
        );

        return $this->ok($hasil);
    }
}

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

    public function ask(TanyaAiRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $jawaban = $this->asisten->jawab(
            pertanyaan: $validated['pertanyaan'],
            riwayat: $validated['riwayat'] ?? [],
        );

        return $this->ok(['jawaban' => $jawaban]);
    }
}

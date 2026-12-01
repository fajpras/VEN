<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class TanyaAiRequest extends FormRequest
{
    public function authorize(): bool
    {
        return $this->user() !== null;
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'pertanyaan'        => ['required', 'string', 'max:1000'],
            'bahasa'            => ['nullable', 'string', 'in:id,en'],
            'riwayat'           => ['nullable', 'array', 'max:8'],
            'riwayat.*.peran'   => ['required_with:riwayat', 'string', 'in:user,assistant,model'],
            'riwayat.*.teks'    => ['required_with:riwayat', 'string', 'max:1000'],
        ];
    }

    /**
     * @return array<string, string>
     */
    public function messages(): array
    {
        return [
            'pertanyaan.required' => 'Pertanyaan tidak boleh kosong.',
            'pertanyaan.max'      => 'Pertanyaan maksimal 1000 karakter.',
            'riwayat.max'         => 'Riwayat percakapan maksimal 8 pesan terakhir.',
            'riwayat.*.peran.in'  => 'Peran riwayat harus berupa user, assistant, atau model.',
        ];
    }
}

<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class BatalUndanganRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        return [
            'alasan' => ['nullable', 'string', 'max:255'],
        ];
    }
}

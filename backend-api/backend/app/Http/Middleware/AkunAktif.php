<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;

class AkunAktif
{
    /**
     * Memastikan pengguna terautentikasi tidak memiliki sanksi aktif dan berstatus `aktif`;
     * jika tidak, mencabut token Sanctum saat ini dan mengembalikan respons 403.
     */
    public function handle(Request $request, Closure $next)
    {
        $user = $request->user();

        if (! $user) {
            return $next($request);
        }

        if ($user->sanksiAktif()) {
            $user->currentAccessToken()?->delete();

            return response()->json(['data' => null, 'message' => 'Akun Anda sedang dikenai sanksi.'], 403);
        }

        if ($user->status !== 'aktif') {
            $user->currentAccessToken()?->delete();

            return response()->json(['data' => null, 'message' => 'Akun Anda sedang dinonaktifkan.'], 403);
        }

        return $next($request);
    }
}

<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Str;
use Symfony\Component\HttpFoundation\Response;

/**
 * Menambahkan HTTP security headers standar (defense-in-depth)
 * serta Request Correlation ID (`X-Request-ID`) ke seluruh respons
 * Web & API untuk korelasi audit log (`log_aktivitas` & `log_keamanan`).
 */
class HeaderKeamanan
{
    public function handle(Request $request, Closure $next): Response
    {
        $incomingId = trim((string) $request->header('X-Request-ID', ''));
        $requestId = $incomingId !== '' ? mb_substr($incomingId, 0, 64) : (string) Str::uuid();
        $request->attributes->set('id_request', $requestId);

        $response = $next($request);

        $response->headers->set('X-Request-ID', $requestId);
        $response->headers->set('X-Content-Type-Options', 'nosniff');
        $response->headers->set('X-Frame-Options', 'DENY');
        $response->headers->set('Referrer-Policy', 'strict-origin-when-cross-origin');
        $response->headers->set('Permissions-Policy', 'geolocation=(), camera=(),microphone=()');

        if ($request->isSecure()) {
            $response->headers->set('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
        }

        return $response;
    }
}

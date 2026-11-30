<?php

namespace App\Policies;

use App\Models\Pengguna;
use App\Models\Undangan;

class UndanganPolicy
{
    public function view(Pengguna $user, Undangan $undangan): bool
    {
        return $this->isPengaju($user, $undangan) || $this->isPenyelenggara($user, $undangan) || $user->isAdmin();
    }

    public function respond(Pengguna $user, Undangan $undangan): bool
    {
        return $this->isPenyelenggara($user, $undangan);
    }

    public function cancel(Pengguna $user, Undangan $undangan): bool
    {
        return $this->isPengaju($user, $undangan) || $this->isPenyelenggara($user, $undangan);
    }

    public function enter(Pengguna $user, Undangan $undangan): bool
    {
        return $this->isPengaju($user, $undangan) || $this->isPenyelenggara($user, $undangan) || $user->isAdmin();
    }

    private function isPengaju(Pengguna $user, Undangan $undangan): bool
    {
        return hash_equals((string) $undangan->id_pengguna, (string) $user->id_pengguna);
    }

    private function isPenyelenggara(Pengguna $user, Undangan $undangan): bool
    {
        $pemilik = $undangan->ruangan?->pameran?->id_pengguna;

        return $pemilik !== null && hash_equals((string) $pemilik, (string) $user->id_pengguna);
    }
}

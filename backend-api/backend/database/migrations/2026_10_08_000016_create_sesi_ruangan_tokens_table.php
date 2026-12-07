<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('sesi_ruangan_tokens', function (Blueprint $table) {
            $table->id('id_token');
            $table->unsignedBigInteger('id_undangan');
            $table->unsignedBigInteger('id_ruangan');
            $table->char('id_pengguna', 36);
            $table->char('token_hash', 64)->unique();
            $table->timestamp('berlaku_hingga');
            $table->timestamp('dicabut_pada')->nullable();
            $table->timestamp('digunakan_pada')->nullable();
            $table->timestamps();

            $table->index(['id_ruangan', 'id_pengguna', 'dicabut_pada'], 'idx_sesi_token_ruangan_user');
            $table->index(['id_undangan', 'dicabut_pada'], 'idx_sesi_token_undangan');

            $table->foreign('id_undangan')
                ->references('id_undangan')
                ->on('undangan')
                ->cascadeOnDelete();
            $table->foreign('id_ruangan')
                ->references('id_ruangan')
                ->on('ruangan')
                ->cascadeOnDelete();
            $table->foreign('id_pengguna')
                ->references('id_pengguna')
                ->on('pengguna')
                ->cascadeOnDelete();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('sesi_ruangan_tokens');
    }
};

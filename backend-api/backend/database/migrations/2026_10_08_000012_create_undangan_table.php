<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('undangan', function (Blueprint $table) {
            $table->bigIncrements('id_undangan');
            $table->uuid('id_pengguna')->index();
            $table->foreign('id_pengguna')->references('id_pengguna')->on('pengguna')->cascadeOnDelete();
            $table->unsignedBigInteger('id_ruangan')->index();
            $table->foreign('id_ruangan')->references('id_ruangan')->on('ruangan')->cascadeOnDelete();
            $table->enum('status', ['diproses', 'disetujui', 'ditolak', 'dibatalkan'])->default('diproses');
            $table->timestamp('waktu');
            $table->unsignedSmallInteger('durasi_menit')->default(30);
            $table->string('catatan', 255)->nullable();
            $table->string('alasan', 255)->nullable();
            $table->timestamp('dibatalkan_pada')->nullable();
            $table->char('dibatalkan_oleh', 36)->nullable();
            $table->foreign('dibatalkan_oleh')->references('id_pengguna')->on('pengguna')->nullOnDelete();
            $table->timestamp('created_at')->useCurrent();
            $table->string('tautan', 255)->nullable()->unique();
            $table->timestamp('kadaluarsa_pada')->nullable();
            $table->timestamp('pengingat_dikirim_pada')->nullable();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('undangan');
    }
};

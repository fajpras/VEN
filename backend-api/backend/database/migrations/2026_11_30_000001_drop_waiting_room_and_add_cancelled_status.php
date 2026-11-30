<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::dropIfExists('permintaan_gabung_ruangan');

        if (DB::getDriverName() === 'mysql') {
            DB::statement("ALTER TABLE `undangan` MODIFY COLUMN `status` ENUM('diproses','disetujui','ditolak','dibatalkan') NOT NULL DEFAULT 'diproses'");
        }

        Schema::table('undangan', function (Blueprint $table) {
            if (! Schema::hasColumn('undangan', 'dibatalkan_pada')) {
                $table->timestamp('dibatalkan_pada')->nullable()->after('alasan');
            }
            if (! Schema::hasColumn('undangan', 'dibatalkan_oleh')) {
                $table->char('dibatalkan_oleh', 36)->nullable()->after('dibatalkan_pada');
                $table->foreign('dibatalkan_oleh')
                    ->references('id_pengguna')
                    ->on('pengguna')
                    ->nullOnDelete();
            }
        });
    }

    public function down(): void
    {
        Schema::table('undangan', function (Blueprint $table) {
            if (Schema::hasColumn('undangan', 'dibatalkan_oleh')) {
                $table->dropForeign(['dibatalkan_oleh']);
                $table->dropColumn('dibatalkan_oleh');
            }
            if (Schema::hasColumn('undangan', 'dibatalkan_pada')) {
                $table->dropColumn('dibatalkan_pada');
            }
        });

        if (DB::getDriverName() === 'mysql') {
            DB::table('undangan')->where('status', 'dibatalkan')->update(['status' => 'ditolak']);
            DB::statement("ALTER TABLE `undangan` MODIFY COLUMN `status` ENUM('diproses','disetujui','ditolak') NOT NULL DEFAULT 'diproses'");
        }

        if (! Schema::hasTable('permintaan_gabung_ruangan')) {
            Schema::create('permintaan_gabung_ruangan', function (Blueprint $table) {
                $table->id('id_permintaan');
                $table->unsignedBigInteger('id_ruangan');
                $table->unsignedBigInteger('id_undangan');
                $table->char('id_pengguna', 36);
                $table->enum('status', ['menunggu', 'disetujui', 'ditolak'])->default('menunggu');
                $table->timestamps();
                $table->unique(['id_undangan', 'id_pengguna']);
            });
        }
    }
};

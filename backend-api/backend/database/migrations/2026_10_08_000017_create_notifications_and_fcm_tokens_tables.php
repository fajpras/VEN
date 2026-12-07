<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (! Schema::hasTable('notifications')) {
            Schema::create('notifications', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->string('type');
                $table->string('notifiable_type');
                $table->char('notifiable_id', 36);
                $table->text('data');
                $table->timestamp('read_at')->nullable();
                $table->timestamps();

                $table->index(['notifiable_type', 'notifiable_id'], 'idx_notifications_notifiable');
                $table->index(['notifiable_id', 'read_at'], 'idx_notifications_unread');
            });
        }

        if (! Schema::hasTable('fcm_tokens')) {
            Schema::create('fcm_tokens', function (Blueprint $table) {
                $table->id();
                $table->char('id_pengguna', 36);
                $table->string('token', 255)->unique();
                $table->string('platform', 32)->default('android');
                $table->timestamp('last_used_at')->nullable();
                $table->timestamps();

                $table->index('id_pengguna', 'idx_fcm_tokens_pengguna');
                $table->foreign('id_pengguna')
                    ->references('id_pengguna')
                    ->on('pengguna')
                    ->cascadeOnDelete();
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('fcm_tokens');
        Schema::dropIfExists('notifications');
    }
};

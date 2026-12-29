package com.study.focuslock;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Sends focus time to your groups as soon as the phone has internet. */
public class SyncJob extends JobService {
    static void schedule(Context c) {
        if (!Cloud.ready(c) || Cloud.groups(c).isEmpty()) return;
        ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(
                new JobInfo.Builder(7, new ComponentName(c, SyncJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPersisted(true)
                        .build());
    }

    @Override
    public boolean onStartJob(JobParameters job) {
        Cloud.run(() -> Cloud.sync(this), (sent, error) -> jobFinished(job, error != null));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters job) { return true; }
}

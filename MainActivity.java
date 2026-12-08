    private TextView photoButton;
    private TextView message;
        message = Ui.pill(this, "", 0xCC000000);
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(message, mp);

        photoButton = Ui.pill(this, Strings.PHOTO, Theme.PHOTO_BTN);
        photoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { handleTrigger(false); }
        });

        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { handleTrigger(true); }
        });
    private void handleTrigger(final boolean isVideo) {
        int delay = settings.timerSeconds();
        if (delay > 0) {
            runCountdown(delay, new Runnable() {
                @Override
                public void run() {
                    if (isVideo) {
                        if (controller != null) controller.toggleRecording();
                    } else {
                        if (controller != null) controller.capturePhoto();
                    }
                }
            });
        } else {
            if (isVideo) {
                if (controller != null) controller.toggleRecording();
            } else {
                if (controller != null) controller.capturePhoto();
            }
        }
    }

    private void runCountdown(final int seconds, final Runnable onComplete) {
        if (seconds <= 0) {
            message.setVisibility(View.GONE);
            onComplete.run();
            return;
        }
        message.setText(String.valueOf(seconds));
        message.setVisibility(View.VISIBLE);
        ui.postDelayed(new Runnable() {
            @Override
            public void run() { runCountdown(seconds - 1, onComplete); }
        }, 1000);
    }
        } else if (id.equals("focus")) {
            int[] modes = { 3, 1, 2 };
            for (int i = 0; i < modes.length; i++) {
                final int md = modes[i];
                if (!caps.supportsAf(md)) continue;
                addOption(focusName(md), controls.afMode == md, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        controls.afMode = md;
                        push();
                        refreshPanel();
                    }
                });
            }
            if (caps.supportsManualFocus()) {
                addOption(Strings.FOCUS_MANUAL, controls.afMode == 0, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        controls.afMode = 0;
                        push();
                        refreshPanel();
                    }
                });
                if (controls.afMode == 0) {
                    int currP = Math.round((controls.focusDistance / caps.minFocusDistance) * 100f);
                    addSeek(100, currP, new Change() {
                        @Override
                        public void onChange(int p) {
                            controls.focusDistance = (p / 100f) * caps.minFocusDistance;
                            push();
                            readout.setText(String.format(Locale.US, "%.1fd", controls.focusDistance));
                        }
                    });
                    readout.setText(String.format(Locale.US, "%.1fd", controls.focusDistance));
                }
            }
            int[] timerOpts = { 0, 3, 5, 10 };
            for (final int t : timerOpts) {
                addOption(Strings.TIMER + ": " + (t == 0 ? Strings.OFF : t + "s"), settings.timerSeconds() == t, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        settings.setTimerSeconds(t);
                        refreshPanel();
                    }
                });
            }
        photoButton.setEnabled(!isRecording);

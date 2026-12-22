package com.supermartijn642.wormhole.generator;

/**
 * Keeps track of the turning rings and the pearl of an ender generator.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
class EnderGeneratorAnimation {

    /**
     * Degrees the outer ring turns each tick at full speed
     */
    private static final float FULL_SPEED = 4.5f;
    /**
     * How much the speed changes each tick when starting and stopping
     */
    private static final float ACCELERATION = FULL_SPEED / 20;
    private static final int POP_IN_TICKS = 8, POP_OUT_TICKS = 6, PULSE_TICKS = 40;

    private boolean initialized, isRunning;
    private float angle, lastAngle, speed;
    /**
     * Angle at which the rings come to a stop, whilst not running
     */
    private float endAngle;
    /**
     * Ticks since the generator started and since it stopped
     */
    private int runningTicks, stoppedTicks = POP_OUT_TICKS;

    public void tick(boolean running){
        if(!this.initialized){
            // The generator could already have been running before it got loaded
            this.initialized = true;
            this.isRunning = running;
            if(running){
                this.speed = FULL_SPEED;
                this.runningTicks = POP_IN_TICKS;
            }
        }else if(running != this.isRunning){
            // The pearl could still be popping in or out, so continue from its current size
            float pearlSize = this.getPearlSize(1);
            this.isRunning = running;
            if(running){
                int ticks = 0;
                while(ticks < POP_IN_TICKS && getPopInSize(ticks) < pearlSize)
                    ticks++;
                this.runningTicks = ticks - 1;
            }else{
                int ticks = 0;
                if(this.runningTicks < POP_IN_TICKS){
                    while(ticks < POP_OUT_TICKS - 1 && getPopOutSize(ticks) > pearlSize)
                        ticks++;
                }
                this.stoppedTicks = ticks - 1;
                // Let the rings run out such that they end up upright
                this.endAngle = (float)Math.ceil((this.angle + this.speed * this.speed / (2 * ACCELERATION)) / 180) * 180;
            }
        }

        this.runningTicks++;
        this.lastAngle = this.angle;
        if(running){
            this.speed = Math.min(this.speed + ACCELERATION, FULL_SPEED);
            this.angle += this.speed;
            if(this.lastAngle >= 360){
                this.angle -= 360;
                this.lastAngle -= 360;
            }
        }else{
            this.stoppedTicks = Math.min(this.stoppedTicks + 1, POP_OUT_TICKS);
            if(this.angle < this.endAngle){
                // Keep turning until the rings are close enough to start slowing down
                float brakingSpeed = (float)Math.sqrt(2 * ACCELERATION * (this.endAngle - this.angle));
                this.speed = Math.min(Math.min(this.speed + ACCELERATION, FULL_SPEED), brakingSpeed);
                this.angle = Math.min(this.angle + this.speed, this.endAngle);
            }else
                this.speed = 0;
        }
    }

    /**
     * @return angle of the outer ring in degrees
     */
    public float getAngle(float partialTicks){
        return this.lastAngle + (this.angle - this.lastAngle) * partialTicks;
    }

    /**
     * @return size of the pearl, {@code 0} if there is none
     */
    public float getPearlSize(float partialTicks){
        if(!this.initialized)
            return 0;
        float time = this.runningTicks + partialTicks;
        float pulse = time < POP_IN_TICKS ? 0 : 0.06f * (float)Math.sin(2 * Math.PI * (time - POP_IN_TICKS) / PULSE_TICKS);
        if(this.isRunning)
            return time < POP_IN_TICKS ? getPopInSize(time) : 1 + pulse;
        float stoppedTime = this.stoppedTicks + partialTicks;
        return getPopOutSize(stoppedTime) * (1 + Math.max(0, 1 - stoppedTime / POP_OUT_TICKS) * pulse);
    }

    private static float getPopInSize(float time){
        return overshoot(time / POP_IN_TICKS, 1.7f);
    }

    private static float getPopOutSize(float time){
        return time >= POP_OUT_TICKS ? 0 : overshoot(1 - time / POP_OUT_TICKS, 1.2f);
    }

    /**
     * Goes from 0 to 1 and slightly past 1 on the way.
     */
    private static float overshoot(float progress, float amount){
        float x = progress - 1;
        return 1 + (amount + 1) * x * x * x + amount * x * x;
    }
}

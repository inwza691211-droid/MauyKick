-- ใส่ไฟล์นี้ในโฟลเดอร์ avatar แล้วแก้ "model" ให้ตรงชื่อไฟล์ .bbmodel
-- โครงกลุ่มที่ต้องมีเพื่อให้พับข้อได้:
--   Waist (pivot ที่สะโพก) > Head, Body, LeftArm > LeftForearm, RightArm > RightForearm
--   LeftLeg > LeftShin, RightLeg > RightShin   (pivot ของ Forearm/Shin อยู่กลางข้อ)
-- ให้ท่อนล่างซ้อนเข้าท่อนบน 1-2 พิกเซล ข้อจะไม่เห็นรอยแยก
local root = models.model

if not muaykick then return end
muaykick:enable()

local function child(part, name) return part and part[name] end
local waist = root.Waist
local upper = waist or root
local parts = {
  { waist, "lean", -1, "twist", 1, nil, 0 },
  { upper.Head, "headPitch", -1, "headYaw", 1, nil, 0 },
  { upper.RightArm, "rArmPitch", 1, nil, 0, "rArmRoll", 1 },
  { upper.LeftArm, "lArmPitch", 1, nil, 0, "lArmRoll", -1 },
  { child(upper.RightArm, "RightForearm"), "rElbow", 1, nil, 0, nil, 0 },
  { child(upper.LeftArm, "LeftForearm"), "lElbow", 1, nil, 0, nil, 0 },
  { root.RightLeg, "rLegPitch", 1, nil, 0, "rLegRoll", 1 },
  { root.LeftLeg, "lLegPitch", 1, nil, 0, "lLegRoll", -1 },
  { child(root.RightLeg, "RightShin"), "rKnee", -1, nil, 0, nil, 0 },
  { child(root.LeftLeg, "LeftShin"), "lKnee", -1, nil, 0, nil, 0 },
}

local function value(name, sign) return name and muaykick:get(name) * sign or 0 end
local wasActive = false

function events.render()
  local active = muaykick:isActive()
  if not active and not wasActive then return end
  for i = 1, 10 do
    local p = parts[i]
    if p[1] then
      if active then
        p[1]:setRot(value(p[2], p[3]), value(p[4], p[5]), value(p[6], p[7]))
      else
        p[1]:setRot(0, 0, 0)
      end
    end
  end
  wasActive = active
end

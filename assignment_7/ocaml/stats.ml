(* Mean, median and mode of a list of integers (OCaml, functional).
   Run: ocaml stats.ml                     (uses sample data)
        ocaml stats.ml 4 8 15 16 23 42
   All data is immutable: every function returns a new value instead of changing one. *)

let sample = [ 12; 7; 3; 7; 9; 3; 15; 7; 3; 10 ]

let mean values =
  let sum = List.fold_left ( + ) 0 values in
  float_of_int sum /. float_of_int (List.length values)

(* Expects a sorted list. *)
let median sorted =
  let n = List.length sorted in
  if n mod 2 = 1 then float_of_int (List.nth sorted (n / 2))
  else float_of_int (List.nth sorted ((n / 2) - 1) + List.nth sorted (n / 2)) /. 2.0

(* Groups a sorted list into (value, count) pairs, e.g. [3; 3; 7] -> [(3, 2); (7, 1)]. *)
let count_runs sorted =
  List.fold_right
    (fun x acc ->
      match acc with
      | (v, c) :: rest when v = x -> (v, c + 1) :: rest
      | _ -> (x, 1) :: acc)
    sorted []

(* Returns every value with the highest count, plus that count. *)
let mode sorted =
  let counts = count_runs sorted in
  let max_count = List.fold_left (fun m (_, c) -> max m c) 0 counts in
  let modes = counts |> List.filter (fun (_, c) -> c = max_count) |> List.map fst in
  (modes, max_count)

(* Ok with the integers, or Error with the first argument that is not one. *)
let parse_args args =
  match List.find_opt (fun s -> int_of_string_opt s = None) args with
  | Some bad -> Error bad
  | None -> Ok (List.map int_of_string args)

let join values = String.concat ", " (List.map string_of_int values)

let () =
  let args = List.tl (Array.to_list Sys.argv) in
  match if args = [] then Ok sample else parse_args args with
  | Error bad ->
      Printf.eprintf "Error: '%s' is not a valid integer\n" bad;
      exit 1
  | Ok values ->
      let sorted = List.sort compare values in
      let modes, max_count = mode sorted in
      let n = List.length values in
      print_endline "=== Statistics (OCaml, functional) ===";
      Printf.printf "Data:   %s\n" (join values);
      Printf.printf "Sorted: %s\n" (join sorted);
      Printf.printf "Count:  %d\n" n;
      Printf.printf "Mean:   %.2f\n" (mean values);
      Printf.printf "Median: %.2f\n" (median sorted);
      if max_count = 1 && n > 1 then print_endline "Mode:   none (every value appears once)"
      else
        Printf.printf "Mode:   %s (appears %d time%s)\n" (join modes) max_count
          (if max_count = 1 then "" else "s")
